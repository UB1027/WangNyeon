package com.wangnyeon.domain.shares.repository;

import com.wangnyeon.domain.recommendations.dto.MatchStatus;

import java.time.LocalDate;
import java.util.List;

public record ShareSnapshot(
    String recommendationId,
    String name,
    int mentionCount,
    double averageRank,
    List<String> mentionedBy,
    int year,
    LocalDate measuredWeek,
    int modelCount,
    MatchStatus status,
    Long placeId,
    Store currentStore,
    List<Store> thenStores,
    String message
) {
    public record Store(
        String name,
        String address,
        LocalDate openedOn,
        LocalDate closedOn
    ) {
    }
}
