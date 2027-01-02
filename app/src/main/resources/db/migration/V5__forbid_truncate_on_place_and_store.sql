-- place와 store는 TRUNCATE하지 않는다. 비우고 다시 넣으면 IDENTITY가 새 번호를 줘서 이미 보낸 링크가 다른 자리를 가리킨다.
-- 규칙을 적어 두기만 하면 급할 때 어기게 되므로 DB가 거절하게 한다. 다시 적재할 때는 V4의 reload_localdata()를 쓴다.
-- DELETE는 막지 않는다. 잘못 들어간 기록 몇 건을 지우는 일은 있을 수 있고, 테스트는 트랜잭션 롤백으로 정리한다.
-- 정말 비워야 하면 테이블 소유자가 ALTER TABLE ... DISABLE TRIGGER로 잠깐 끄고, 그 사실을 남긴다.
CREATE FUNCTION forbid_truncate() RETURNS TRIGGER
    LANGUAGE plpgsql
AS
$$
BEGIN
    RAISE EXCEPTION '% 테이블은 TRUNCATE할 수 없습니다. 비우고 다시 넣으면 id가 바뀌어 이미 보낸 링크가 다른 자리를 가리킵니다.', TG_TABLE_NAME
        USING HINT = '인허가 데이터는 localdata_staging에 넣고 CALL reload_localdata()로 적재하세요.';
END;
$$;

CREATE TRIGGER trg_place_forbid_truncate
    BEFORE TRUNCATE
    ON place
    FOR EACH STATEMENT
EXECUTE FUNCTION forbid_truncate();

CREATE TRIGGER trg_store_forbid_truncate
    BEFORE TRUNCATE
    ON store
    FOR EACH STATEMENT
EXECUTE FUNCTION forbid_truncate();
