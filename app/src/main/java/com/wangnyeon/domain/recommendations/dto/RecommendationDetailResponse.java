package com.wangnyeon.domain.recommendations.dto;

import java.time.LocalDate;
import java.util.List;

public record RecommendationDetailResponse(
    String id,
    String name,
    int mentionCount,
    double averageRank,
    List<String> mentionedBy,
    int year,
    LocalDate measuredWeek,
    int modelCount,
    MatchStatus status,
    Long placeId,
    StoreResponse currentStore,
    List<StoreResponse> thenStores,
    String message,
    List<StoreResponse> placeHistory
) {
}
