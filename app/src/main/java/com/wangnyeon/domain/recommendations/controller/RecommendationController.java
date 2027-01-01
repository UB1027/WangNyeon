package com.wangnyeon.domain.recommendations.controller;

import com.wangnyeon.domain.recommendations.dto.RecommendationDetailResponse;
import com.wangnyeon.domain.recommendations.dto.RecommendationListResponse;
import com.wangnyeon.domain.recommendations.service.RecommendationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/recommendations")
public class RecommendationController {
    private final RecommendationService recommendationService;

    public RecommendationController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    @GetMapping
    public RecommendationListResponse getRecommendations(@RequestParam int year) {
        return recommendationService.getRecommendations(year);
    }

    @GetMapping("/{recommendationId}")
    public RecommendationDetailResponse getRecommendation(
        @PathVariable String recommendationId,
        @RequestParam int year
    ) {
        return recommendationService.getRecommendation(recommendationId, year);
    }
}
