package com.wangnyeon.domain.shares.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.wangnyeon.domain.recommendations.dto.MatchStatus;
import com.wangnyeon.domain.recommendations.dto.RecommendationDetailResponse;
import com.wangnyeon.domain.recommendations.dto.StoreResponse;
import com.wangnyeon.domain.recommendations.service.RecommendationService;
import com.wangnyeon.domain.shares.dto.ShareResponse;
import com.wangnyeon.domain.shares.repository.ShareRepository;
import com.wangnyeon.domain.shares.repository.ShareSnapshot;
import com.wangnyeon.global.exception.ErrorCode;
import com.wangnyeon.global.exception.WangNyeonException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ShareServiceTest {

    private static final LocalDate MEASURED_WEEK = LocalDate.of(2026, 12, 28);
    private static final String MESSAGE = "AI 추천 맛집 '카페 충장', 2010년에 '충장다방' 있던 자리야. (광주 동구 충장로 1)";

    private static final RecommendationDetailResponse LOCATED = new RecommendationDetailResponse(
        "cafe", "카페 충장", 3, 1.3, List.of("GPT", "Claude", "Gemini"), 2010, MEASURED_WEEK, 3,
        MatchStatus.DIFFERENT_STORE, 10L,
        new StoreResponse("Cafe 충장", "광주 동구 충장로 1", LocalDate.of(2012, 9, 1), null),
        List.of(new StoreResponse("충장다방", "광주 동구 충장로 1", LocalDate.of(1995, 3, 1), LocalDate.of(2012, 6, 30))),
        MESSAGE);

    private static final ShareSnapshot SNAPSHOT = new ShareSnapshot(
        "cafe", "카페 충장", 3, 1.3, List.of("GPT", "Claude", "Gemini"), 2010, MEASURED_WEEK, 3,
        MatchStatus.DIFFERENT_STORE, 10L,
        new ShareSnapshot.Store("Cafe 충장", "광주 동구 충장로 1", LocalDate.of(2012, 9, 1), null),
        List.of(new ShareSnapshot.Store("충장다방", "광주 동구 충장로 1", LocalDate.of(1995, 3, 1), LocalDate.of(2012, 6, 30))),
        MESSAGE);

    private final RecommendationService recommendationService = mock(RecommendationService.class);
    private final ShareRepository shareRepository = mock(ShareRepository.class);
    private final ShareIdGenerator shareIdGenerator = mock(ShareIdGenerator.class);
    private final ShareService service = new ShareService(recommendationService, shareRepository, shareIdGenerator);

    @Test
    void 추천_결과를_스냅샷으로_저장하고_새_id를_돌려준다() {
        given(recommendationService.getRecommendation("cafe", 2010)).willReturn(LOCATED);
        given(shareRepository.findIdByKey("cafe", 2010, MEASURED_WEEK)).willReturn(Optional.empty());
        given(shareIdGenerator.generate()).willReturn("aB3dE5gH7j");
        given(shareRepository.insertIfAbsent("aB3dE5gH7j", SNAPSHOT)).willReturn(true);

        assertThat(service.create("cafe", 2010)).isEqualTo(new CreatedShare("aB3dE5gH7j", true));
    }

    @Test
    void 같은_추천_연도_측정_주의_링크가_있으면_저장하지_않고_그_id를_돌려준다() {
        given(recommendationService.getRecommendation("cafe", 2010)).willReturn(LOCATED);
        given(shareRepository.findIdByKey("cafe", 2010, MEASURED_WEEK)).willReturn(Optional.of("old0000000"));

        assertThat(service.create("cafe", 2010)).isEqualTo(new CreatedShare("old0000000", false));
        verify(shareRepository, never()).insertIfAbsent(anyString(), any());
    }

    @Test
    void 측정_주를_모르면_예전_링크를_찾지_않고_새로_만든다() {
        RecommendationDetailResponse unknownWeek = new RecommendationDetailResponse(
            "cafe", "카페 충장", 3, 1.3, List.of("GPT", "Claude", "Gemini"), 2010, null, 3,
            MatchStatus.DIFFERENT_STORE, 10L, LOCATED.currentStore(), LOCATED.thenStores(), MESSAGE);
        given(recommendationService.getRecommendation("cafe", 2010)).willReturn(unknownWeek);
        given(shareIdGenerator.generate()).willReturn("aB3dE5gH7j");
        given(shareRepository.insertIfAbsent(eq("aB3dE5gH7j"), any())).willReturn(true);

        assertThat(service.create("cafe", 2010)).isEqualTo(new CreatedShare("aB3dE5gH7j", true));
        verify(shareRepository, never()).findIdByKey(anyString(), anyInt(), any());
    }

    @Test
    void 위치를_정하지_못한_추천은_NOT_SHAREABLE을_던지고_저장하지_않는다() {
        given(recommendationService.getRecommendation("bakery", 2010)).willReturn(new RecommendationDetailResponse(
            "bakery", "궁전제과", 2, 2.0, List.of("GPT", "Claude"), 2010, MEASURED_WEEK, 3,
            MatchStatus.AMBIGUOUS, null, null, List.of(), null));

        assertThatThrownBy(() -> service.create("bakery", 2010))
            .isInstanceOf(WangNyeonException.class)
            .extracting("errorCode").isEqualTo(ErrorCode.NOT_SHAREABLE);
        verify(shareRepository, never()).insertIfAbsent(anyString(), any());
    }

    @Test
    void 추천_조회가_실패하면_그_예외를_그대로_던진다() {
        given(recommendationService.getRecommendation("gone", 2010)).willThrow(new WangNyeonException(ErrorCode.NOT_FOUND));

        assertThatThrownBy(() -> service.create("gone", 2010))
            .isInstanceOf(WangNyeonException.class)
            .extracting("errorCode").isEqualTo(ErrorCode.NOT_FOUND);
    }

    @Test
    void 동시에_같은_추천을_공유해_저장에_밀리면_먼저_저장된_id를_돌려준다() {
        given(recommendationService.getRecommendation("cafe", 2010)).willReturn(LOCATED);
        given(shareRepository.findIdByKey("cafe", 2010, MEASURED_WEEK))
            .willReturn(Optional.empty(), Optional.of("first00000"));
        given(shareIdGenerator.generate()).willReturn("late000000");
        given(shareRepository.insertIfAbsent("late000000", SNAPSHOT)).willReturn(false);

        assertThat(service.create("cafe", 2010)).isEqualTo(new CreatedShare("first00000", false));
    }

    @Test
    void id가_겹치면_새_id로_다시_저장한다() {
        given(recommendationService.getRecommendation("cafe", 2010)).willReturn(LOCATED);
        given(shareRepository.findIdByKey("cafe", 2010, MEASURED_WEEK)).willReturn(Optional.empty());
        given(shareIdGenerator.generate()).willReturn("dup0000000", "new0000000");
        given(shareRepository.insertIfAbsent("dup0000000", SNAPSHOT)).willReturn(false);
        given(shareRepository.insertIfAbsent("new0000000", SNAPSHOT)).willReturn(true);

        assertThat(service.create("cafe", 2010)).isEqualTo(new CreatedShare("new0000000", true));
    }

    @Test
    void id가_계속_겹치면_정해진_횟수만_시도하고_실패한다() {
        given(recommendationService.getRecommendation("cafe", 2010)).willReturn(LOCATED);
        given(shareRepository.findIdByKey("cafe", 2010, MEASURED_WEEK)).willReturn(Optional.empty());
        given(shareIdGenerator.generate()).willReturn("dup0000000");
        given(shareRepository.insertIfAbsent(anyString(), any())).willReturn(false);

        assertThatThrownBy(() -> service.create("cafe", 2010)).isInstanceOf(IllegalStateException.class);
        verify(shareRepository, times(3)).insertIfAbsent(eq("dup0000000"), any());
    }

    @Test
    void 공유_링크의_스냅샷을_응답으로_돌려준다() {
        given(shareRepository.findSnapshotById("aB3dE5gH7j")).willReturn(Optional.of(SNAPSHOT));

        ShareResponse response = service.getShare("aB3dE5gH7j");

        assertThat(response).isEqualTo(new ShareResponse(
            "aB3dE5gH7j", "cafe", "카페 충장", 3, 1.3, List.of("GPT", "Claude", "Gemini"), 2010, MEASURED_WEEK, 3,
            MatchStatus.DIFFERENT_STORE, 10L,
            new StoreResponse("Cafe 충장", "광주 동구 충장로 1", LocalDate.of(2012, 9, 1), null),
            List.of(new StoreResponse("충장다방", "광주 동구 충장로 1", LocalDate.of(1995, 3, 1), LocalDate.of(2012, 6, 30))),
            MESSAGE));
        verify(recommendationService, never()).getRecommendation(anyString(), anyInt());
    }

    @Test
    void 없는_공유_링크면_NOT_FOUND를_던진다() {
        given(shareRepository.findSnapshotById("missing")).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.getShare("missing"))
            .isInstanceOf(WangNyeonException.class)
            .extracting("errorCode").isEqualTo(ErrorCode.NOT_FOUND);
    }
}
