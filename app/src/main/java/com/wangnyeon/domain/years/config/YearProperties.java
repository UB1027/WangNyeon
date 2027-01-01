package com.wangnyeon.domain.years.config;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("wangnyeon.years")
public record YearProperties(@Min(1900) int min) {
}
