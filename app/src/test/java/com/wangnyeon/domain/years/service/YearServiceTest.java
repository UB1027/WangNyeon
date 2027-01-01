package com.wangnyeon.domain.years.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.wangnyeon.domain.years.config.YearProperties;
import com.wangnyeon.domain.years.dto.YearRangeResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class YearServiceTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final YearProperties PROPERTIES = new YearProperties(1990);

    @Test
    void 연도_범위는_설정한_최소_연도부터_올해까지다() {
        Clock clock = Clock.fixed(Instant.parse("2026-06-01T00:00:00Z"), SEOUL);

        assertThat(new YearService(PROPERTIES, clock).getYearRange())
            .isEqualTo(new YearRangeResponse(1990, 2026));
    }

    @Test
    void 한국_시간_12월_31일_23시59분59초까지는_그해가_최대_연도다() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-31T14:59:59Z"), SEOUL);

        assertThat(new YearService(PROPERTIES, clock).getYearRange().maxYear()).isEqualTo(2026);
    }

    @Test
    void 한국_시간_1월_1일_0시가_되면_최대_연도가_바뀐다() {
        // UTC로는 아직 2026-12-31 15:00
        Clock clock = Clock.fixed(Instant.parse("2026-12-31T15:00:00Z"), SEOUL);

        assertThat(new YearService(PROPERTIES, clock).getYearRange().maxYear()).isEqualTo(2027);
    }

    @Test
    void 최소_연도가_올해와_같으면_생성된다() {
        Clock clock = Clock.fixed(Instant.parse("2026-06-01T00:00:00Z"), SEOUL);

        assertThat(new YearService(new YearProperties(2026), clock).getYearRange())
            .isEqualTo(new YearRangeResponse(2026, 2026));
    }

    @Test
    void 최소_연도가_올해보다_크면_생성에_실패한다() {
        Clock clock = Clock.fixed(Instant.parse("2026-06-01T00:00:00Z"), SEOUL);

        assertThatThrownBy(() -> new YearService(new YearProperties(2027), clock))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("wangnyeon.years.min(2027)");
    }
}
