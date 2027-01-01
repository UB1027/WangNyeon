package com.wangnyeon.domain.years.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.wangnyeon.domain.years.dto.YearRangeResponse;
import com.wangnyeon.domain.years.service.YearService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(YearController.class)
class YearControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private YearService yearService;

    @Test
    void 선택_가능한_연도_범위를_반환한다() {
        given(yearService.getYearRange()).willReturn(new YearRangeResponse(1990, 2027));

        assertThat(mvc.get().uri("/years"))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo("""
                        {"minYear": 1990, "maxYear": 2027}
                        """);
    }
}