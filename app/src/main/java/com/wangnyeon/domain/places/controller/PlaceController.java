package com.wangnyeon.domain.places.controller;

import com.wangnyeon.domain.places.dto.PlaceTimelineResponse;
import com.wangnyeon.domain.places.service.PlaceService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/places")
public class PlaceController {
    private final PlaceService placeService;

    public PlaceController(PlaceService placeService) {
        this.placeService = placeService;
    }

    @GetMapping("/{placeId}/timeline")
    public PlaceTimelineResponse getTimeline(@PathVariable long placeId) {
        return placeService.getTimeline(placeId);
    }
}
