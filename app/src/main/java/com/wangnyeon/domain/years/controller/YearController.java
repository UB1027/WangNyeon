package com.wangnyeon.domain.years.controller;

import com.wangnyeon.domain.years.dto.YearRangeResponse;
import com.wangnyeon.domain.years.service.YearService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/years")
public class YearController {
    private final YearService yearService;

    public YearController(YearService yearService) {
        this.yearService = yearService;
    }

    @GetMapping
    public YearRangeResponse getYearRange() {
        return yearService.getYearRange();
    }
}
