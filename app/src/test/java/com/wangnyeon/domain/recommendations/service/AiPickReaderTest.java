package com.wangnyeon.domain.recommendations.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.wangnyeon.domain.recommendations.client.GenRankClient;
import com.wangnyeon.domain.recommendations.config.GenRankProperties;
import com.wangnyeon.global.exception.WangNyeonException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClientException;

class AiPickReaderTest {

    private static final GenRankProperties PROPERTIES = new GenRankProperties(
        "http://genrank.test", "key", "ko", "gwangju", List.of("q"), 10,
        Duration.ofHours(6), Duration.ofMinutes(1), Duration.ofSeconds(2), Duration.ofSeconds(5));

    @Test
    void 첫_조회가_실패하면_backoff_동안_GenRank를_다시_부르지_않는다() {
        GenRankClient client = mock(GenRankClient.class);
        given(client.getQuestionResults(any())).willThrow(new RestClientException("down"));
        Clock clock = Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneId.of("Asia/Seoul"));
        AiPickReader reader = new AiPickReader(client, PROPERTIES, clock);

        assertThatThrownBy(reader::read).isInstanceOf(WangNyeonException.class);
        assertThatThrownBy(reader::read).isInstanceOf(WangNyeonException.class);

        verify(client, times(1)).getQuestionResults("q");
    }
}
