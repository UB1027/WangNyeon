package com.wangnyeon.domain.recommendations.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.wangnyeon.domain.recommendations.dto.MatchStatus;
import com.wangnyeon.domain.recommendations.dto.RecommendationDetailResponse;
import com.wangnyeon.domain.recommendations.dto.RecommendationListResponse;
import com.wangnyeon.domain.recommendations.dto.RecommendationSummaryResponse;
import com.wangnyeon.domain.recommendations.dto.StoreResponse;
import com.wangnyeon.domain.recommendations.service.RecommendationService;
import com.wangnyeon.global.exception.ErrorCode;
import com.wangnyeon.global.exception.WangNyeonException;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.server.ResponseStatusException;

@WebMvcTest(RecommendationController.class)
class RecommendationControllerTest {

    private static final LocalDate MEASURED_WEEK = LocalDate.of(2026, 12, 28);
    private static final StoreResponse OLD = new StoreResponse("충장다방", "광주 동구 충장로 1", LocalDate.of(1995, 3, 1), LocalDate.of(2012, 6, 30));
    private static final StoreResponse CURRENT = new StoreResponse("Cafe 충장", "광주 동구 충장로 1", LocalDate.of(2012, 9, 1), null);
    private static final String MESSAGE = "AI 추천 맛집 '카페 충장', 2010년에 '충장다방' 있던 자리야. (광주 동구 충장로 1)";

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private RecommendationService recommendationService;

    @Test
    void 고른_해의_추천_목록을_반환한다() {
        given(recommendationService.getRecommendations(2010)).willReturn(new RecommendationListResponse(2010, MEASURED_WEEK, 3, List.of(
            new RecommendationSummaryResponse("cafe", "카페 충장", 3, 1.3, MatchStatus.DIFFERENT_STORE, 10L, CURRENT, List.of(OLD), MESSAGE),
            new RecommendationSummaryResponse("bakery", "궁전제과", 2, 2.0, MatchStatus.AMBIGUOUS, null, null, List.of(), null)
        )));

        assertThat(mvc.get().uri("/recommendations").param("year", "2010"))
            .hasStatusOk()
            .bodyJson()
            .isStrictlyEqualTo("""
                {
                  "year": 2010,
                  "measuredWeek": "2026-12-28",
                  "modelCount": 3,
                  "recommendations": [
                    {
                      "id": "cafe",
                      "name": "카페 충장",
                      "mentionCount": 3,
                      "averageRank": 1.3,
                      "status": "DIFFERENT_STORE",
                      "placeId": 10,
                      "currentStore": {"name": "Cafe 충장", "address": "광주 동구 충장로 1", "openedOn": "2012-09-01", "closedOn": null},
                      "thenStores": [
                        {"name": "충장다방", "address": "광주 동구 충장로 1", "openedOn": "1995-03-01", "closedOn": "2012-06-30"}
                      ],
                      "message": "AI 추천 맛집 '카페 충장', 2010년에 '충장다방' 있던 자리야. (광주 동구 충장로 1)"
                    },
                    {
                      "id": "bakery",
                      "name": "궁전제과",
                      "mentionCount": 2,
                      "averageRank": 2.0,
                      "status": "AMBIGUOUS",
                      "placeId": null,
                      "currentStore": null,
                      "thenStores": [],
                      "message": null
                    }
                  ]
                }
                """);
    }

    @Test
    void 고른_해의_추천_상세를_반환한다() {
        given(recommendationService.getRecommendation("cafe", 2010)).willReturn(new RecommendationDetailResponse(
            "cafe", "카페 충장", 3, 1.3, List.of("ChatGPT", "Gemini", "Claude"), 2010, MEASURED_WEEK, 3,
            MatchStatus.DIFFERENT_STORE, 10L, CURRENT, List.of(OLD), MESSAGE, List.of(OLD, CURRENT)));

        assertThat(mvc.get().uri("/recommendations/{recommendationId}", "cafe").param("year", "2010"))
            .hasStatusOk()
            .bodyJson()
            .isStrictlyEqualTo("""
                {
                  "id": "cafe",
                  "name": "카페 충장",
                  "mentionCount": 3,
                  "averageRank": 1.3,
                  "mentionedBy": ["ChatGPT", "Gemini", "Claude"],
                  "year": 2010,
                  "measuredWeek": "2026-12-28",
                  "modelCount": 3,
                  "status": "DIFFERENT_STORE",
                  "placeId": 10,
                  "currentStore": {"name": "Cafe 충장", "address": "광주 동구 충장로 1", "openedOn": "2012-09-01", "closedOn": null},
                  "thenStores": [
                    {"name": "충장다방", "address": "광주 동구 충장로 1", "openedOn": "1995-03-01", "closedOn": "2012-06-30"}
                  ],
                  "message": "AI 추천 맛집 '카페 충장', 2010년에 '충장다방' 있던 자리야. (광주 동구 충장로 1)",
                  "placeHistory": [
                    {"name": "충장다방", "address": "광주 동구 충장로 1", "openedOn": "1995-03-01", "closedOn": "2012-06-30"},
                    {"name": "Cafe 충장", "address": "광주 동구 충장로 1", "openedOn": "2012-09-01", "closedOn": null}
                  ]
                }
                """);
    }

    @Test
    void 연도가_없으면_400을_JSON으로_반환한다() {
        assertThat(mvc.get().uri("/recommendations"))
            .hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .extractingPath("$.code").isEqualTo("INVALID_INPUT");
    }

    @Test
    void 없는_추천이면_404를_JSON으로_반환한다() {
        given(recommendationService.getRecommendation("nope", 2010))
            .willThrow(new WangNyeonException(ErrorCode.NOT_FOUND));

        assertThat(mvc.get().uri("/recommendations/{recommendationId}", "nope").param("year", "2010"))
            .hasStatus(HttpStatus.NOT_FOUND)
            .bodyJson()
            .extractingPath("$.code").isEqualTo("NOT_FOUND");
    }

    @Test
    void 예상하지_못한_오류는_500을_JSON으로_반환한다() {
        given(recommendationService.getRecommendations(2010)).willThrow(new IllegalStateException("boom"));

        assertThat(mvc.get().uri("/recommendations").param("year", "2010"))
            .hasStatus(HttpStatus.INTERNAL_SERVER_ERROR)
            .bodyJson()
            .extractingPath("$.code").isEqualTo("INTERNAL_ERROR");
    }

    @Test
    void 상태가_정해진_Spring_예외는_그_상태를_유지한다() {
        given(recommendationService.getRecommendations(2010))
            .willThrow(new ResponseStatusException(HttpStatus.CONFLICT));

        assertThat(mvc.get().uri("/recommendations").param("year", "2010"))
            .hasStatus(HttpStatus.CONFLICT);
    }
}
