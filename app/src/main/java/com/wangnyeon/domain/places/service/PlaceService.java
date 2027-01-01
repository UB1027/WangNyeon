package com.wangnyeon.domain.places.service;

import com.wangnyeon.domain.places.dto.PlaceTimelineResponse;
import com.wangnyeon.domain.places.dto.TimelineStoreResponse;
import com.wangnyeon.domain.places.repository.PlaceRepository;
import com.wangnyeon.domain.places.repository.PlaceRow;
import com.wangnyeon.global.exception.ErrorCode;
import com.wangnyeon.global.exception.WangNyeonException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PlaceService {

    private final PlaceRepository placeRepository;

    public PlaceService(PlaceRepository placeRepository) {
        this.placeRepository = placeRepository;
    }

    public PlaceTimelineResponse getTimeline(long placeId) {
        PlaceRow place = placeRepository.findById(placeId)
            .orElseThrow(() -> new WangNyeonException(ErrorCode.NOT_FOUND));
        List<TimelineStoreResponse> stores = placeRepository.findStoresByPlaceId(placeId).stream()
            .map(TimelineStoreResponse::from)
            .toList();
        return new PlaceTimelineResponse(place.id(), place.roadAddress(), place.lotAddress(), stores);
    }
}
