package com.wangnyeon.domain.recommendations.dto;

import com.wangnyeon.domain.recommendations.repository.StoreRow;

import java.time.LocalDate;

public record StoreResponse(
    String name,
    String address,
    LocalDate openedOn,
    LocalDate closedOn
) {
    public static StoreResponse from(StoreRow row) {
        return new StoreResponse(row.name(), row.address(), row.openedOn(), row.closedOn());
    }
}
