package com.wangnyeon.domain.recommendations.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.List;

@Validated
@ConfigurationProperties("wangnyeon.genrank")
public record GenRankProperties(
    @NotBlank String baseUrl,
    String apiKey,
    @NotBlank String language,
    @NotBlank String regionId,
    @NotEmpty List<@NotBlank String> questionSlugs,
    @Min(1) @Max(50) int limit,
    @NotNull Duration cacheTtl,
    @NotNull Duration failureBackoff,
    @NotNull Duration connectTimeout,
    @NotNull Duration readTimeout
) {
    public boolean hasApiKey() {
        return apiKey != null && !apiKey.isBlank();
    }
}
