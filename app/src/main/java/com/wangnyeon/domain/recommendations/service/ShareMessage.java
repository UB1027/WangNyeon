package com.wangnyeon.domain.recommendations.service;

import com.wangnyeon.domain.recommendations.repository.StoreRow;

import java.util.List;

final class ShareMessage {

    private static final int MAX_NAMED_STORES = 2;

    private ShareMessage() {
    }

    static String of(AiPick pick, StoreRow current, ThenStoreMatch match, int year) {
        String subject = "AI 추천 맛집 '%s', ".formatted(pick.name());
        String where = " (%s)".formatted(current.address());
        String body = switch (match.status()) {
            case SAME_STORE -> "%d년에도 같은 자리에 있던 그 가게야.".formatted(year);
            case DIFFERENT_STORE -> describeDifferent(match.thenStores(), year);
            case NO_RECORD -> "%d년에는 그 자리에 음식점 기록이 없어.".formatted(year);
            case AMBIGUOUS, UNMATCHED -> throw new IllegalArgumentException("위치를 정하지 못한 추천은 문장을 만들 수 없습니다: " + match.status());
        };
        return subject + body + where;
    }

    private static String describeDifferent(List<StoreRow> thenStores, int year) {
        if (thenStores.size() == 1) {
            return "%d년에 '%s' 있던 자리야.".formatted(year, thenStores.getFirst().name());
        }
        // 한 지번에 여러 층이 있으면 그해 가게가 여럿이다. 층은 알 수 없으므로 "자리" 대신 "건물"이라고 쓴다.
        String named = String.join(", ", thenStores.stream()
            .limit(MAX_NAMED_STORES)
            .map(store -> "'" + store.name() + "'")
            .toList());
        int rest = thenStores.size() - MAX_NAMED_STORES;
        String others = rest > 0 ? " 외 %d곳".formatted(rest) : "";
        return "%d년에 %s%s 있던 건물이야.".formatted(year, named, others);
    }
}
