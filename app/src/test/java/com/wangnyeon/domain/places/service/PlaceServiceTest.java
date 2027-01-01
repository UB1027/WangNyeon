package com.wangnyeon.domain.places.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.wangnyeon.domain.places.dto.PlaceTimelineResponse;
import com.wangnyeon.domain.places.dto.TimelineStoreResponse;
import com.wangnyeon.domain.places.repository.PlaceRepository;
import com.wangnyeon.domain.places.repository.PlaceRow;
import com.wangnyeon.domain.places.repository.PlaceStoreRow;
import com.wangnyeon.global.exception.ErrorCode;
import com.wangnyeon.global.exception.WangNyeonException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PlaceServiceTest {

    private final PlaceRepository placeRepository = mock(PlaceRepository.class);
    private final PlaceService service = new PlaceService(placeRepository);

    @Test
    void 자리의_주소와_가게_변천사를_돌려준다() {
        given(placeRepository.findById(10L)).willReturn(Optional.of(new PlaceRow(10L, "광주 동구 충장로 1", "광주 동구 충장로1가 1")));
        given(placeRepository.findStoresByPlaceId(10L)).willReturn(List.of(
            new PlaceStoreRow(1L, "충장다방", LocalDate.of(1995, 3, 1), LocalDate.of(2012, 6, 30)),
            new PlaceStoreRow(2L, "Cafe 충장", LocalDate.of(2012, 9, 1), null)));

        PlaceTimelineResponse response = service.getTimeline(10L);

        assertThat(response).isEqualTo(new PlaceTimelineResponse(10L, "광주 동구 충장로 1", "광주 동구 충장로1가 1", List.of(
            new TimelineStoreResponse("충장다방", LocalDate.of(1995, 3, 1), LocalDate.of(2012, 6, 30)),
            new TimelineStoreResponse("Cafe 충장", LocalDate.of(2012, 9, 1), null))));
    }

    @Test
    void 가게_기록이_없는_자리는_빈_변천사를_돌려준다() {
        given(placeRepository.findById(10L)).willReturn(Optional.of(new PlaceRow(10L, null, "광주 동구 충장로1가 1")));
        given(placeRepository.findStoresByPlaceId(10L)).willReturn(List.of());

        assertThat(service.getTimeline(10L).stores()).isEmpty();
    }

    @Test
    void 없는_자리면_NOT_FOUND를_던지고_가게를_조회하지_않는다() {
        given(placeRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.getTimeline(999L))
            .isInstanceOf(WangNyeonException.class)
            .extracting("errorCode").isEqualTo(ErrorCode.NOT_FOUND);
        verify(placeRepository, never()).findStoresByPlaceId(anyLong());
    }
}
