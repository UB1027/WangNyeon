package com.wangnyeon.domain.years.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.wangnyeon.domain.years.dto.YearRangeResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class YearServiceTest {

    @Test
    void 최대_연도는_한국_시간_기준_올해다() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-31T17:00:00Z"), ZoneId.of("Asia/Seoul"));
        YearService yearService = new YearService(1990, clock);

        assertThat(yearService.getYearRange()).isEqualTo(new YearRangeResponse(1990, 2027));
    }
}