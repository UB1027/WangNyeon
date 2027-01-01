package com.wangnyeon.domain.places.dto;

import com.wangnyeon.domain.places.repository.PlaceStoreRow;

import java.time.LocalDate;

public record TimelineStoreResponse(
    String name,
    LocalDate openedOn,
    LocalDate closedOn
) {
    public static TimelineStoreResponse from(PlaceStoreRow row) {
        return new TimelineStoreResponse(row.name(), row.openedOn(), row.closedOn());
    }
}
