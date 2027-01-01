package com.wangnyeon.domain.recommendations.dto;

import java.util.List;

public record RecommendationSummaryResponse(
    String id,
    String name,
    int mentionCount,
    double averageRank,
    MatchStatus status,
    Long placeId,
    StoreResponse currentStore,
    List<StoreResponse> thenStores,
    String message
) {
}
