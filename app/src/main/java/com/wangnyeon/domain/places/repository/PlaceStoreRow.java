package com.wangnyeon.domain.places.repository;

import java.time.LocalDate;

public record PlaceStoreRow(
    long id,
    String name,
    LocalDate openedOn,
    LocalDate closedOn
) {
}
