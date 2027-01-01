package com.wangnyeon.domain.years.service;

import com.wangnyeon.domain.years.config.YearProperties;
import com.wangnyeon.domain.years.dto.YearRangeResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Year;

@Service
public class YearService {
    private final int minYear;
    private final Clock clock;

    public YearService(YearProperties properties, Clock clock) {
        int currentYear = Year.now(clock).getValue();
        if (properties.min() > currentYear) {
            throw new IllegalStateException(
                    "wangnyeon.years.min(" + properties.min() + ")이 올해(" + currentYear + ")보다 큽니다.");
        }
        this.minYear = properties.min();
        this.clock = clock;
    }

    public YearRangeResponse getYearRange() {
        return new YearRangeResponse(minYear, Year.now(clock).getValue());
    }
}
