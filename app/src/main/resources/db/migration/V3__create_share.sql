-- 단톡방에 보내는 공유 링크.
-- GenRank 측정 주가 바뀌면 추천 id가 목록에서 빠질 수 있어서, 링크를 열 때 다시 계산하지 않고 공유한 순간의 결과를 snapshot에 저장한다.
CREATE TABLE share
(
    id                VARCHAR(16)  PRIMARY KEY,
    recommendation_id VARCHAR(200) NOT NULL,
    year              INTEGER      NOT NULL,
    measured_week     DATE,
    snapshot          JSONB        NOT NULL,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    -- 같은 측정 주의 같은 추천·연도는 결과가 같으니 링크 하나를 같이 쓴다.
    -- 측정 주를 모르면(NULL) 결과가 같은지 알 수 없어서 묶지 않는다. 묶으면 몇 주 전 결과를 담은 링크가 계속 재사용된다.
    CONSTRAINT uq_share_recommendation_year_week UNIQUE (recommendation_id, year, measured_week)
);
