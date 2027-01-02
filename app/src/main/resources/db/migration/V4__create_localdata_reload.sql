-- 인허가 데이터를 다시 적재해도 place.id와 store.id가 바뀌지 않게 하는 적재 경로.
-- 추천 응답, 변천사 API(/places/{id}/timeline), 공유 스냅샷이 place.id를 담는다. 지우고 다시 넣으면 IDENTITY가 새 번호를 줘서
-- 이미 보낸 링크가 다른 자리를 가리키거나 404가 된다. 그래서 적재는 지우지 않고 자연 키로 upsert한다.
--   place: lot_address (층·호를 뺀 지번 주소)
--   store: management_no (인허가 관리번호)
--
-- 적재 방법
--   1. localdata_staging을 비운다. (이 테이블은 TRUNCATE해도 된다)
--   2. 파싱한 인허가 기록을 localdata_staging에 넣는다. lot_address는 지금까지와 같은 규칙으로 층·호를 뺀 값이어야 한다.
--      규칙이 달라지면 같은 자리가 다른 키가 되어 새 id로 들어간다.
--   3. CALL reload_localdata();
-- 이번 데이터에 없는 자리와 가게는 지우지 않는다. 폐업한 가게가 이 서비스의 핵심 데이터이고, 지우면 그 자리의 링크가 404가 된다.

-- 적재 대기 테이블. 파일에서 바로 넣을 수 있게 제약을 두지 않고, 잘못된 기록은 reload_localdata()가 걸러낸다.
-- 다시 만들 수 있는 중간 데이터라 WAL을 남기지 않는다.
CREATE UNLOGGED TABLE localdata_staging
(
    seq           BIGINT GENERATED ALWAYS AS IDENTITY,
    management_no TEXT,
    lot_address   TEXT,
    road_address  TEXT,
    name          TEXT,
    opened_on     DATE,
    closed_on     DATE
);

CREATE PROCEDURE reload_localdata()
    LANGUAGE plpgsql
AS
$$
DECLARE
    staged_count  BIGINT;
    skipped_count BIGINT;
    place_count   BIGINT;
    store_count   BIGINT;
BEGIN
    SELECT count(*) INTO staged_count FROM localdata_staging;

    -- 키가 비었거나 기간이 뒤집힌 기록은 store 제약(NOT NULL, chk_store_period)에 걸린다. 한 건 때문에 전체가 실패하지 않게 건너뛴다.
    -- 조건이 NULL이어도 지우도록 IS NOT TRUE로 비교한다.
    DELETE FROM localdata_staging
    WHERE (btrim(management_no) <> ''
        AND btrim(lot_address) <> ''
        AND btrim(name) <> ''
        AND opened_on IS NOT NULL
        AND (closed_on IS NULL OR closed_on >= opened_on)) IS NOT TRUE;
    GET DIAGNOSTICS skipped_count = ROW_COUNT;

    -- 한 자리에 가게가 여럿이면 도로명 주소가 있는 기록 중 가장 최근에 연 가게의 것을 쓴다.
    -- 이번 데이터에 도로명 주소가 없으면 기존 값을 지우지 않는다. 값이 같으면 행을 다시 쓰지 않는다.
    INSERT INTO place (lot_address, road_address)
    SELECT DISTINCT ON (lot_address) lot_address, NULLIF(btrim(road_address), '')
    FROM localdata_staging
    ORDER BY lot_address, NULLIF(btrim(road_address), '') IS NULL, opened_on DESC, seq DESC
    ON CONFLICT (lot_address) DO UPDATE
        SET road_address = EXCLUDED.road_address
        WHERE EXCLUDED.road_address IS NOT NULL
          AND place.road_address IS DISTINCT FROM EXCLUDED.road_address;
    GET DIAGNOSTICS place_count = ROW_COUNT;

    -- 같은 관리번호가 여러 번 들어오면 나중에 넣은 기록을 쓴다. 한 INSERT에서 같은 키를 두 번 갱신하면 에러가 난다.
    -- 주소가 바뀐 가게는 새 자리로 옮긴다. 원래 자리는 가게가 없어도 남긴다.
    INSERT INTO store (management_no, place_id, name, opened_on, closed_on)
    SELECT DISTINCT ON (s.management_no) s.management_no, p.id, s.name, s.opened_on, s.closed_on
    FROM localdata_staging s
    JOIN place p ON p.lot_address = s.lot_address
    ORDER BY s.management_no, s.seq DESC
    ON CONFLICT (management_no) DO UPDATE
        SET place_id  = EXCLUDED.place_id,
            name      = EXCLUDED.name,
            opened_on = EXCLUDED.opened_on,
            closed_on = EXCLUDED.closed_on
        WHERE (store.place_id, store.name, store.opened_on, store.closed_on)
                  IS DISTINCT FROM (EXCLUDED.place_id, EXCLUDED.name, EXCLUDED.opened_on, EXCLUDED.closed_on);
    GET DIAGNOSTICS store_count = ROW_COUNT;

    TRUNCATE localdata_staging;

    RAISE NOTICE 'reload_localdata: 대기 %건 중 %건 건너뜀, 자리 %건·가게 %건 추가 또는 변경',
        staged_count, skipped_count, place_count, store_count;
END;
$$;
