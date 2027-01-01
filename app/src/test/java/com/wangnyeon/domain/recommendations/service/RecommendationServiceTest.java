package com.wangnyeon.domain.recommendations.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.wangnyeon.domain.recommendations.dto.MatchStatus;
import com.wangnyeon.domain.recommendations.dto.RecommendationDetailResponse;
import com.wangnyeon.domain.recommendations.dto.RecommendationListResponse;
import com.wangnyeon.domain.recommendations.dto.RecommendationSummaryResponse;
import com.wangnyeon.domain.recommendations.dto.StoreResponse;
import com.wangnyeon.domain.recommendations.repository.StoreRepository;
import com.wangnyeon.domain.recommendations.repository.StoreRow;
import com.wangnyeon.domain.years.config.YearProperties;
import com.wangnyeon.domain.years.service.YearService;
import com.wangnyeon.global.exception.ErrorCode;
import com.wangnyeon.global.exception.WangNyeonException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RecommendationServiceTest {

    private static final LocalDate MEASURED_WEEK = LocalDate.of(2026, 12, 28);
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2027-01-01T03:00:00Z"), ZoneId.of("Asia/Seoul"));

    private static final AiPick CAFE = new AiPick("cafe", "카페 충장", 3, 1.3333, List.of("ChatGPT", "Gemini", "Claude"));
    private static final AiPick BAKERY = new AiPick("bakery", "궁전제과", 2, 2.0, List.of("ChatGPT", "Gemini"));
    private static final AiPick UNKNOWN = new AiPick("unknown", "없는가게", 1, 5.0, List.of("Claude"));

    private static final StoreRow OLD_CAFE_PLACE = store(1, 10, "충장다방", "1995-03-01", "2012-06-30");
    private static final StoreRow CURRENT_CAFE = store(2, 10, "Cafe 충장", "2012-09-01", null);
    private static final StoreRow BAKERY_A = store(3, 20, "궁전제과", "2000-01-01", null);
    private static final StoreRow BAKERY_B = store(4, 30, "궁전 제과", "2003-01-01", null);

    private final AiPickReader aiPickReader = mock(AiPickReader.class);
    private final StoreRepository storeRepository = mock(StoreRepository.class);
    private final RecommendationService service = new RecommendationService(
        aiPickReader, storeRepository, new YearService(new YearProperties(1990), CLOCK));

    @Test
    void 추천_가게를_그_시절_가게와_함께_돌려준다() {
        given(aiPickReader.read()).willReturn(new AiPicks(MEASURED_WEEK, 3, List.of(CAFE, BAKERY, UNKNOWN)));
        given(storeRepository.findOpenStoresByNames(List.of("카페 충장", "궁전제과", "없는가게")))
            .willReturn(Map.of("카페 충장", List.of(CURRENT_CAFE), "궁전제과", List.of(BAKERY_A, BAKERY_B)));
        given(storeRepository.findStoresByPlaceIds(Set.of(10L)))
            .willReturn(Map.of(10L, List.of(OLD_CAFE_PLACE, CURRENT_CAFE)));

        RecommendationListResponse response = service.getRecommendations(2010);

        assertThat(response.year()).isEqualTo(2010);
        assertThat(response.measuredWeek()).isEqualTo(MEASURED_WEEK);
        assertThat(response.modelCount()).isEqualTo(3);
        assertThat(response.recommendations())
            .extracting(RecommendationSummaryResponse::id, RecommendationSummaryResponse::status)
            .containsExactly(
                tuple("cafe", MatchStatus.DIFFERENT_STORE),
                tuple("bakery", MatchStatus.AMBIGUOUS),
                tuple("unknown", MatchStatus.UNMATCHED));

        RecommendationSummaryResponse cafe = response.recommendations().getFirst();
        assertThat(cafe.averageRank()).isEqualTo(1.3);
        assertThat(cafe.currentStore()).isEqualTo(StoreResponse.from(CURRENT_CAFE));
        assertThat(cafe.thenStores()).containsExactly(StoreResponse.from(OLD_CAFE_PLACE));
        assertThat(cafe.message()).isEqualTo("AI 추천 맛집 '카페 충장', 2010년에 '충장다방' 있던 자리야. (광주 동구 충장로 1)");
    }

    @Test
    void 위치를_정하지_못한_추천은_가게와_문장이_비어_있다() {
        given(aiPickReader.read()).willReturn(new AiPicks(MEASURED_WEEK, 3, List.of(BAKERY)));
        given(storeRepository.findOpenStoresByNames(any())).willReturn(Map.of("궁전제과", List.of(BAKERY_A, BAKERY_B)));
        given(storeRepository.findStoresByPlaceIds(any())).willReturn(Map.of());

        RecommendationSummaryResponse bakery = service.getRecommendations(2010).recommendations().getFirst();

        assertThat(bakery.status()).isEqualTo(MatchStatus.AMBIGUOUS);
        assertThat(bakery.currentStore()).isNull();
        assertThat(bakery.thenStores()).isEmpty();
        assertThat(bakery.message()).isNull();
    }

    @Test
    void 같은_자리에_같은_이름_영업_기록이_여럿이면_위치를_정한다() {
        StoreRow duplicate = store(5, 10, "Cafe 충장", "2013-01-01", null);
        given(aiPickReader.read()).willReturn(new AiPicks(MEASURED_WEEK, 3, List.of(CAFE)));
        given(storeRepository.findOpenStoresByNames(any())).willReturn(Map.of("카페 충장", List.of(CURRENT_CAFE, duplicate)));
        given(storeRepository.findStoresByPlaceIds(Set.of(10L)))
            .willReturn(Map.of(10L, List.of(OLD_CAFE_PLACE, CURRENT_CAFE, duplicate)));

        RecommendationSummaryResponse cafe = service.getRecommendations(2010).recommendations().getFirst();

        assertThat(cafe.status()).isEqualTo(MatchStatus.DIFFERENT_STORE);
        assertThat(cafe.currentStore()).isEqualTo(StoreResponse.from(CURRENT_CAFE));
    }

    @Test
    void 추천이_없으면_DB를_조회하지_않는다() {
        given(aiPickReader.read()).willReturn(new AiPicks(MEASURED_WEEK, 0, List.of()));

        assertThat(service.getRecommendations(2010).recommendations()).isEmpty();
        verifyNoInteractions(storeRepository);
    }

    @Test
    void 최소_연도보다_이른_해는_INVALID_INPUT이고_GenRank를_부르지_않는다() {
        assertThatThrownBy(() -> service.getRecommendations(1989))
            .isInstanceOf(WangNyeonException.class)
            .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
        verify(aiPickReader, never()).read();
    }

    @Test
    void 올해보다_늦은_해는_INVALID_INPUT이다() {
        assertThatThrownBy(() -> service.getRecommendation("cafe", 2028))
            .isInstanceOf(WangNyeonException.class)
            .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);
    }

    @Test
    void 최소_연도와_올해는_고를_수_있다() {
        given(aiPickReader.read()).willReturn(new AiPicks(MEASURED_WEEK, 0, List.of()));

        assertThat(service.getRecommendations(1990).year()).isEqualTo(1990);
        assertThat(service.getRecommendations(2027).year()).isEqualTo(2027);
    }

    @Test
    void 상세는_꼽은_AI와_그_자리_이력을_함께_돌려준다() {
        given(aiPickReader.read()).willReturn(new AiPicks(MEASURED_WEEK, 3, List.of(CAFE, BAKERY)));
        given(storeRepository.findOpenStoresByNames(List.of("카페 충장")))
            .willReturn(Map.of("카페 충장", List.of(CURRENT_CAFE)));
        given(storeRepository.findStoresByPlaceIds(Set.of(10L)))
            .willReturn(Map.of(10L, List.of(OLD_CAFE_PLACE, CURRENT_CAFE)));

        RecommendationDetailResponse response = service.getRecommendation("cafe", 2020);

        assertThat(response.id()).isEqualTo("cafe");
        assertThat(response.mentionedBy()).containsExactly("ChatGPT", "Gemini", "Claude");
        assertThat(response.year()).isEqualTo(2020);
        assertThat(response.status()).isEqualTo(MatchStatus.SAME_STORE);
        assertThat(response.thenStores()).containsExactly(StoreResponse.from(CURRENT_CAFE));
        assertThat(response.placeHistory())
            .containsExactly(StoreResponse.from(OLD_CAFE_PLACE), StoreResponse.from(CURRENT_CAFE));
    }

    @Test
    void 목록에_없는_추천_id는_NOT_FOUND다() {
        given(aiPickReader.read()).willReturn(new AiPicks(MEASURED_WEEK, 3, List.of(CAFE)));

        assertThatThrownBy(() -> service.getRecommendation("nope", 2010))
            .isInstanceOf(WangNyeonException.class)
            .extracting("errorCode").isEqualTo(ErrorCode.NOT_FOUND);
        verifyNoInteractions(storeRepository);
    }

    private static StoreRow store(long id, long placeId, String name, String openedOn, String closedOn) {
        return new StoreRow(id, placeId, name, name.toLowerCase().replaceAll("[^0-9a-z가-힣]", ""), "광주 동구 충장로 1",
            LocalDate.parse(openedOn), closedOn == null ? null : LocalDate.parse(closedOn));
    }
}
