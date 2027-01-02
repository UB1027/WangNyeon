package com.wangnyeon.domain.recommendations.dto;

/**
 * AI 추천 가게를 그 시절 가게로 설명할 수 있는지.
 */
public enum MatchStatus {
    /** 고른 해에도 같은 가게가 그 자리에 있었다. 주인이 바뀌어 다시 신고한 같은 이름 가게도 포함한다. */
    SAME_STORE,
    /** 고른 해에는 다른 가게가 그 자리에 있었다. */
    DIFFERENT_STORE,
    /** 고른 해에 그 자리의 음식점 인허가 기록이 없다. 음식점이 아닌 가게였을 수 있다. */
    NO_RECORD,
    /** 같은 이름의 영업 중인 가게가 여러 자리에 있어 어느 곳인지 정할 수 없다. 체인점이 대부분이다. */
    AMBIGUOUS,
    /** 영업 중인 가게 중에 이름이 맞는 곳이 없다. */
    UNMATCHED;

    /** 지금 가게의 자리를 정했는지. 정한 추천만 그 시절 가게와 공유 문장이 있다. */
    public boolean isLocated() {
        return switch (this) {
            case SAME_STORE, DIFFERENT_STORE, NO_RECORD -> true;
            case AMBIGUOUS, UNMATCHED -> false;
        };
    }
}
