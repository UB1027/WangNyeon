package com.wangnyeon.domain.recommendations.dto;

import java.time.LocalDate;
import java.util.List;

public record RecommendationListResponse(
    int year,
    LocalDate measuredWeek,
    int modelCount,
    List<RecommendationSummaryResponse> recommendations
) {
}
