-- 인허가 업소명의 법인 표기((주), ㈜, 주식회사 등)는 GenRank 이름에 없어서 비교 전에 뺀다.
CREATE OR REPLACE FUNCTION store_name_key(name TEXT) RETURNS TEXT
    LANGUAGE sql
    IMMUTABLE
    STRICT
    PARALLEL SAFE
RETURN regexp_replace(
    regexp_replace(lower(name), '\(주\)|㈜|주식회사|\(유\)|유한회사', '', 'g'),
    '[^0-9a-z가-힣]', '', 'g');

-- name_key는 STORED 생성 컬럼이라 함수를 바꿔도 기존 값이 그대로다. 행을 갱신해 다시 계산한다.
UPDATE store SET name = name;
