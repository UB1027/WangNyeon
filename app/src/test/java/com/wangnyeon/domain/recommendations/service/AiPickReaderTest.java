package com.wangnyeon.domain.recommendations.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.wangnyeon.domain.recommendations.client.GenRankClient;
import com.wangnyeon.domain.recommendations.client.dto.GenRankQuestionResultsResponse;
import com.wangnyeon.domain.recommendations.client.dto.GenRankQuestionResultsResponse.Entity;
import com.wangnyeon.domain.recommendations.client.dto.GenRankQuestionResultsResponse.Model;
import com.wangnyeon.domain.recommendations.client.dto.GenRankQuestionResultsResponse.Response;
import com.wangnyeon.domain.recommendations.config.GenRankProperties;
import com.wangnyeon.global.exception.WangNyeonException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClientException;

class AiPickReaderTest {

    private static final LocalDate WEEK = LocalDate.of(2026, 12, 28);
    private static final List<Model> MODELS = List.of(
        new Model("gpt", "ChatGPT"), new Model("gemini", "Gemini"), new Model("claude", "Claude"));

    private final GenRankClient client = mock(GenRankClient.class);
    private final MutableClock clock = new MutableClock(Instant.parse("2027-01-01T00:00:00Z"));

    @Test
    void 첫_조회가_실패하면_backoff_동안_GenRank를_다시_부르지_않는다() {
        given(client.getQuestionResults(any())).willThrow(new RestClientException("down"));
        AiPickReader reader = reader(List.of("q"), 10);

        assertThatThrownBy(reader::read).isInstanceOf(WangNyeonException.class);
        assertThatThrownBy(reader::read).isInstanceOf(WangNyeonException.class);

        verify(client, times(1)).getQuestionResults("q");
    }

    @Test
    void 많이_꼽힌_순_평균_순위_순으로_정렬하고_limit까지만_돌려준다() {
        given(client.getQuestionResults("q")).willReturn(result(
            response("gpt", entity("a", "가게A", 1), entity("b", "가게B", 2), entity("c", "가게C", 3)),
            response("gemini", entity("b", "가게B", 1), entity("a", "가게A", 3)),
            response("claude", entity("b", "가게B", 2))));

        AiPicks picks = reader(List.of("q"), 2).read();

        assertThat(picks.picks())
            .extracting(AiPick::id, AiPick::mentionCount, AiPick::averageRank)
            .containsExactly(tuple("b", 3, 5.0 / 3), tuple("a", 2, 2.0));
        assertThat(picks.modelCount()).isEqualTo(3);
        assertThat(picks.measuredWeek()).isEqualTo(WEEK);
    }

    @Test
    void 같은_AI가_여러_질문에서_꼽으면_가장_좋은_순위_하나만_센다() {
        given(client.getQuestionResults("q1")).willReturn(result(response("gpt", entity("a", "가게A", 3))));
        given(client.getQuestionResults("q2")).willReturn(result(response("gpt", entity("a", "가게A", 1))));

        AiPick pick = reader(List.of("q1", "q2"), 10).read().picks().getFirst();

        assertThat(pick.mentionCount()).isEqualTo(1);
        assertThat(pick.averageRank()).isEqualTo(1.0);
        assertThat(pick.mentionedBy()).containsExactly("ChatGPT");
    }

    @Test
    void 실패한_답변과_순위_있는_답이_아닌_항목은_세지_않는다() {
        given(client.getQuestionResults("q")).willReturn(result(
            new Response("gpt", "error", List.of(entity("a", "가게A", 1))),
            response("gemini", new Entity("b", "가게B", null, "answer"), new Entity("c", "가게C", 1, "source"))));

        AiPicks picks = reader(List.of("q"), 10).read();

        assertThat(picks.picks()).isEmpty();
        assertThat(picks.modelCount()).isEqualTo(1);
    }

    @Test
    void 질문_하나가_실패해도_나머지_질문으로_목록을_만든다() {
        given(client.getQuestionResults("q1")).willThrow(new RestClientException("429"));
        given(client.getQuestionResults("q2")).willReturn(result(response("gpt", entity("a", "가게A", 1))));

        assertThat(reader(List.of("q1", "q2"), 10).read().picks())
            .extracting(AiPick::id)
            .containsExactly("a");
    }

    @Test
    void 갱신이_실패하면_가진_목록을_쓰고_backoff_뒤에_다시_부른다() {
        given(client.getQuestionResults("q"))
            .willReturn(result(response("gpt", entity("a", "가게A", 1))))
            .willThrow(new RestClientException("down"))
            .willReturn(result(response("gpt", entity("b", "가게B", 1))));
        AiPickReader reader = reader(List.of("q"), 10);

        assertThat(reader.read().picks()).extracting(AiPick::id).containsExactly("a");

        clock.advance(Duration.ofHours(6));   // TTL 만료 → 갱신 실패 → 가진 목록
        assertThat(reader.read().picks()).extracting(AiPick::id).containsExactly("a");

        clock.advance(Duration.ofSeconds(59)); // backoff(1분) 안 → 다시 부르지 않음
        assertThat(reader.read().picks()).extracting(AiPick::id).containsExactly("a");

        clock.advance(Duration.ofSeconds(1));  // backoff 지남 → 새 목록
        assertThat(reader.read().picks()).extracting(AiPick::id).containsExactly("b");

        verify(client, times(3)).getQuestionResults("q");
    }

    private AiPickReader reader(List<String> slugs, int limit) {
        GenRankProperties properties = new GenRankProperties(
            "http://genrank.test", "key", "ko", "gwangju", slugs, limit,
            Duration.ofHours(6), Duration.ofMinutes(1), Duration.ofSeconds(2), Duration.ofSeconds(5));
        return new AiPickReader(client, properties, clock);
    }

    private static GenRankQuestionResultsResponse result(Response... responses) {
        return new GenRankQuestionResultsResponse(WEEK, MODELS, List.of(responses));
    }

    private static Response response(String modelId, Entity... entities) {
        return new Response(modelId, "ok", List.of(entities));
    }

    private static Entity entity(String id, String name, int rank) {
        return new Entity(id, name, rank, "answer");
    }

    private static final class MutableClock extends Clock {
        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        private void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("Asia/Seoul");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
