package com.wangnyeon.domain.recommendations.repository;

import java.time.LocalDate;

public record StoreRow(
    long id,
    long placeId,
    String name,
    String nameKey,
    String address,
    LocalDate openedOn,
    LocalDate closedOn
) {
}
