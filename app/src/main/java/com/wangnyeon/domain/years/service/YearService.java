package com.wangnyeon.domain.years.service;

import com.wangnyeon.domain.years.dto.YearRangeResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Year;

@Service
public class YearService {
    private final int minYear;
    private final Clock clock;

    YearService(@Value("${wangnyeon.years.min}") int minYear, Clock clock) {
        this.minYear = minYear;
        this.clock = clock;
    }

    public YearRangeResponse getYearRange() {
        return new YearRangeResponse(minYear, Year.now(clock).getValue());
    }
}
