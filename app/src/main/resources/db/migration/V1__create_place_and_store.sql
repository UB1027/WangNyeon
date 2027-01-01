-- 행정안전부 인허가 데이터(일반음식점·휴게음식점)를 담는 테이블.
-- place: 물리적인 자리. 층·호를 뺀 지번 주소 하나가 자리 하나다.
-- store: 인허가 한 건. 같은 place에 시기를 달리해 여러 가게가 들어선다.

-- 가게 이름 비교용 키. 소문자로 바꾸고 한글·영문·숫자만 남긴다.
-- store.name_key와 GenRank 가게 이름 매칭 쿼리가 모두 이 함수를 써서, 정규화 규칙을 DB 한 곳에만 둔다.
CREATE FUNCTION store_name_key(name TEXT) RETURNS TEXT
    LANGUAGE sql
    IMMUTABLE
    STRICT
    PARALLEL SAFE
RETURN regexp_replace(lower(name), '[^0-9a-z가-힣]', '', 'g');

CREATE TABLE place
(
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    lot_address  VARCHAR(200) NOT NULL UNIQUE,
    road_address VARCHAR(200)
);

CREATE TABLE store
(
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    management_no VARCHAR(50)  NOT NULL UNIQUE,
    place_id      BIGINT       NOT NULL REFERENCES place (id),
    name          VARCHAR(200) NOT NULL,
    name_key      VARCHAR(200) GENERATED ALWAYS AS (store_name_key(name)) STORED,
    opened_on     DATE         NOT NULL,
    closed_on     DATE,
    CONSTRAINT chk_store_period CHECK (closed_on IS NULL OR closed_on >= opened_on)
);

CREATE INDEX idx_store_place_opened_on ON store (place_id, opened_on);
CREATE INDEX idx_store_open_name_key ON store (name_key) WHERE closed_on IS NULL;
