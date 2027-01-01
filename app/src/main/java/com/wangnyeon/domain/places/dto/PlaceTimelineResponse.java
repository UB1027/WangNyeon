package com.wangnyeon.domain.places.dto;

import java.util.List;

public record PlaceTimelineResponse(
    long placeId,
    String roadAddress,
    String lotAddress,
    List<TimelineStoreResponse> stores
) {
}
