package com.wangnyeon.domain.shares.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ShareCreateRequest(
    @NotBlank String recommendationId,
    @NotNull Integer year
) {
}
