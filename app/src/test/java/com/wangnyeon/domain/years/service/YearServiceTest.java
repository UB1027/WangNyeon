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
    void 최대_연도는_한국_시간_기준_올해다() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-31T17:00:00Z"), SEOUL);
        YearService yearService = new YearService(PROPERTIES, clock);

        assertThat(yearService.getYearRange()).isEqualTo(new YearRangeResponse(1990, 2027));
    }

    @Test
    void 한국_시간으로_아직_12월_31일이면_최대_연도는_작년이다() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-31T14:59:59Z"), SEOUL);
        YearService yearService = new YearService(PROPERTIES, clock);

        assertThat(yearService.getYearRange().maxYear()).isEqualTo(2026);
    }

    @Test
    void 최소_연도가_올해보다_크면_생성에_실패한다() {
        Clock clock = Clock.fixed(Instant.parse("2026-06-01T00:00:00Z"), SEOUL);

        assertThatThrownBy(() -> new YearService(new YearProperties(2030), clock))
                .isInstanceOf(IllegalStateException.class);
    }
}