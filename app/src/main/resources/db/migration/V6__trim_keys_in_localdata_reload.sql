-- V4의 reload_localdata()는 키의 공백을 다듬지 않아서, 파일마다 앞뒤 공백이나 연속 공백이 다르면
-- 같은 자리·가게가 다른 키가 되어 새 id로 들어갔다. 자연 키가 곧 id를 지키는 기준이므로 넣기 전에 다듬는다.

-- 이미 들어간 키도 같은 규칙으로 맞춘다. UPDATE는 id를 바꾸지 않는다.
-- 맞춘 뒤 겹치는 키가 있으면 UNIQUE 위반으로 이 마이그레이션이 실패한다. 그때는 이미 같은 자리가 두 id로 나뉜 것이라 손으로 합쳐야 한다.
UPDATE place
SET lot_address = regexp_replace(btrim(lot_address), '\s+', ' ', 'g')
WHERE lot_address <> regexp_replace(btrim(lot_address), '\s+', ' ', 'g');

UPDATE store
SET management_no = btrim(management_no)
WHERE management_no <> btrim(management_no);

CREATE OR REPLACE PROCEDURE reload_localdata()
    LANGUAGE plpgsql
AS
$$
DECLARE
    staged_count  BIGINT;
    skipped_count BIGINT;
    place_count   BIGINT;
    store_count   BIGINT;
BEGIN
    -- 적재 중에 다른 적재나 대기 기록 추가가 끼어들지 않게 한다. 트랜잭션이 끝나면 풀린다.
    LOCK TABLE localdata_staging IN EXCLUSIVE MODE;

    SELECT count(*) INTO staged_count FROM localdata_staging;

    -- 키를 다듬는다. 지번 주소는 앞뒤 공백을 빼고 연속 공백을 한 칸으로 줄인다.
    UPDATE localdata_staging
    SET management_no = btrim(management_no),
        lot_address   = regexp_replace(btrim(lot_address), '\s+', ' ', 'g'),
        road_address  = NULLIF(regexp_replace(btrim(road_address), '\s+', ' ', 'g'), ''),
        name          = btrim(name);

    -- 키가 비었거나, 기간이 뒤집혔거나, 컬럼 길이(V1)를 넘는 기록은 건너뛴다. 한 건 때문에 전체 적재가 실패하지 않게 한다.
    -- 조건이 NULL이어도 지우도록 IS NOT TRUE로 비교한다.
    DELETE FROM localdata_staging
    WHERE (management_no <> ''
        AND lot_address <> ''
        AND name <> ''
        AND char_length(management_no) <= 50
        AND char_length(lot_address) <= 200
        AND char_length(name) <= 200
        AND (road_address IS NULL OR char_length(road_address) <= 200)
        AND opened_on IS NOT NULL
        AND (closed_on IS NULL OR closed_on >= opened_on)) IS NOT TRUE;
    GET DIAGNOSTICS skipped_count = ROW_COUNT;

    -- 같은 관리번호가 여러 번 들어오면 나중에 넣은 기록만 남긴다.
    -- 자리를 넣기 전에 지워야 예전 기록의 주소로 가게가 하나도 없는 자리가 생기지 않는다.
    DELETE FROM localdata_staging s
    WHERE EXISTS (SELECT 1
                  FROM localdata_staging t
                  WHERE t.management_no = s.management_no
                    AND t.seq > s.seq);

    -- 한 자리에 가게가 여럿이면 도로명 주소가 있는 기록 중 가장 최근에 연 가게의 것을 쓴다.
    -- 이번 데이터에 도로명 주소가 없으면 기존 값을 지우지 않는다. 값이 같으면 행을 다시 쓰지 않는다.
    INSERT INTO place (lot_address, road_address)
    SELECT DISTINCT ON (lot_address) lot_address, road_address
    FROM localdata_staging
    ORDER BY lot_address, road_address IS NULL, opened_on DESC, seq DESC
    ON CONFLICT (lot_address) DO UPDATE
        SET road_address = EXCLUDED.road_address
        WHERE EXCLUDED.road_address IS NOT NULL
          AND place.road_address IS DISTINCT FROM EXCLUDED.road_address;
    GET DIAGNOSTICS place_count = ROW_COUNT;

    -- 관리번호마다 기록이 하나만 남아 있다. 주소가 바뀐 가게는 새 자리로 옮기고, 원래 자리는 남긴다.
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