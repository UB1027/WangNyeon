package com.wangnyeon.domain.places.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.wangnyeon.domain.places.dto.PlaceTimelineResponse;
import com.wangnyeon.domain.places.dto.TimelineStoreResponse;
import com.wangnyeon.domain.places.service.PlaceService;
import com.wangnyeon.global.exception.ErrorCode;
import com.wangnyeon.global.exception.WangNyeonException;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(PlaceController.class)
class PlaceControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private PlaceService placeService;

    @Test
    void 자리의_가게_변천사를_반환한다() {
        given(placeService.getTimeline(10L)).willReturn(new PlaceTimelineResponse(10L, "광주 동구 충장로 1", "광주 동구 충장로1가 1", List.of(
            new TimelineStoreResponse("충장다방", LocalDate.of(1995, 3, 1), LocalDate.of(2012, 6, 30)),
            new TimelineStoreResponse("Cafe 충장", LocalDate.of(2012, 9, 1), null)
        )));

        assertThat(mvc.get().uri("/places/{placeId}/timeline", 10))
            .hasStatusOk()
            .bodyJson()
            .isStrictlyEqualTo("""
                {
                  "placeId": 10,
                  "roadAddress": "광주 동구 충장로 1",
                  "lotAddress": "광주 동구 충장로1가 1",
                  "stores": [
                    {"name": "충장다방", "openedOn": "1995-03-01", "closedOn": "2012-06-30"},
                    {"name": "Cafe 충장", "openedOn": "2012-09-01", "closedOn": null}
                  ]
                }
                """);
    }

    @Test
    void 숫자가_아닌_자리_id는_400을_JSON으로_반환한다() {
        assertThat(mvc.get().uri("/places/{placeId}/timeline", "abc"))
            .hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .extractingPath("$.code").isEqualTo("INVALID_INPUT");
    }

    @Test
    void 없는_자리면_404를_JSON으로_반환한다() {
        given(placeService.getTimeline(999L)).willThrow(new WangNyeonException(ErrorCode.NOT_FOUND));

        assertThat(mvc.get().uri("/places/{placeId}/timeline", 999))
            .hasStatus(HttpStatus.NOT_FOUND)
            .bodyJson()
            .extractingPath("$.code").isEqualTo("NOT_FOUND");
    }
}
