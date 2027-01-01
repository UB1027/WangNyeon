package com.wangnyeon.domain.recommendations.service;

import com.wangnyeon.domain.recommendations.dto.MatchStatus;
import com.wangnyeon.domain.recommendations.repository.StoreRow;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

public record ThenStoreMatch(
    MatchStatus status,
    List<StoreRow> thenStores
) {

    public static ThenStoreMatch of(StoreRow current, List<StoreRow> placeStores, int year) {
        LocalDate yearStart = LocalDate.of(year, 1, 1);
        LocalDate yearEnd = LocalDate.of(year, 12, 31);

        List<StoreRow> thenStores = placeStores.stream()
            .filter(store -> operatedDays(store, yearStart, yearEnd) > 0)
            .sorted(Comparator
                .comparingLong((StoreRow store) -> operatedDays(store, yearStart, yearEnd)).reversed()
                .thenComparing(StoreRow::openedOn)
                .thenComparingLong(StoreRow::id))
            .toList();

        if (thenStores.isEmpty()) {
            return new ThenStoreMatch(MatchStatus.NO_RECORD, List.of());
        }
        boolean sameStore = thenStores.stream().anyMatch(store -> isSameStore(store, current));
        return new ThenStoreMatch(sameStore ? MatchStatus.SAME_STORE : MatchStatus.DIFFERENT_STORE, thenStores);
    }

    // 주인이 바뀌어 폐업 후 다시 신고하면 관리번호가 새로 생긴다. 같은 자리의 같은 이름이면 같은 가게로 본다.
    private static boolean isSameStore(StoreRow store, StoreRow current) {
        return store.id() == current.id() || store.nameKey().equals(current.nameKey());
    }

    // 그해 [yearStart, yearEnd] 안에서 영업한 날 수. 개업일과 폐업일 모두 영업한 날로 센다.
    private static long operatedDays(StoreRow store, LocalDate yearStart, LocalDate yearEnd) {
        LocalDate from = store.openedOn().isAfter(yearStart) ? store.openedOn() : yearStart;
        LocalDate to = store.closedOn() == null || store.closedOn().isAfter(yearEnd) ? yearEnd : store.closedOn();
        return Math.max(0, ChronoUnit.DAYS.between(from, to) + 1);
    }
}
