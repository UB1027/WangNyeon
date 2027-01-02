package com.wangnyeon.domain.shares.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.wangnyeon.domain.recommendations.dto.MatchStatus;
import com.wangnyeon.domain.recommendations.dto.StoreResponse;
import com.wangnyeon.domain.shares.dto.ShareResponse;
import com.wangnyeon.domain.shares.service.CreatedShare;
import com.wangnyeon.domain.shares.service.ShareService;
import com.wangnyeon.global.exception.ErrorCode;
import com.wangnyeon.global.exception.WangNyeonException;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(ShareController.class)
class ShareControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private ShareService shareService;

    @Test
    void 새_공유_링크를_만들면_201과_Location을_반환한다() {
        given(shareService.create("cafe", 2010)).willReturn(new CreatedShare("aB3dE5gH7j", true));

        assertThat(mvc.post().uri("/shares")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"recommendationId": "cafe", "year": 2010}
                """))
            .hasStatus(HttpStatus.CREATED)
            .hasHeader("Location", "http://localhost/shares/aB3dE5gH7j")
            .bodyJson()
            .isStrictlyEqualTo("""
                {"shareId": "aB3dE5gH7j"}
                """);
    }

    @Test
    void 이미_있는_공유_링크면_200과_같은_id를_반환한다() {
        given(shareService.create("cafe", 2010)).willReturn(new CreatedShare("aB3dE5gH7j", false));

        assertThat(mvc.post().uri("/shares")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"recommendationId": "cafe", "year": 2010}
                """))
            .hasStatusOk()
            .hasHeader("Location", "http://localhost/shares/aB3dE5gH7j")
            .bodyJson()
            .extractingPath("$.shareId").isEqualTo("aB3dE5gH7j");
    }

    @Test
    void 추천_id가_비어_있으면_400을_JSON으로_반환한다() {
        assertThat(mvc.post().uri("/shares")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"recommendationId": " ", "year": 2010}
                """))
            .hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .extractingPath("$.code").isEqualTo("INVALID_INPUT");
        verify(shareService, never()).create(anyString(), anyInt());
    }

    @Test
    void 연도가_없으면_400을_JSON으로_반환한다() {
        assertThat(mvc.post().uri("/shares")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"recommendationId": "cafe"}
                """))
            .hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .extractingPath("$.code").isEqualTo("INVALID_INPUT");
    }

    @Test
    void 읽을_수_없는_본문이면_400을_JSON으로_반환한다() {
        assertThat(mvc.post().uri("/shares")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"recommendationId": "cafe", "year": "abc"}
                """))
            .hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .extractingPath("$.code").isEqualTo("INVALID_INPUT");
    }

    @Test
    void 공유할_수_없는_추천이면_409를_JSON으로_반환한다() {
        given(shareService.create("bakery", 2010)).willThrow(new WangNyeonException(ErrorCode.NOT_SHAREABLE));

        assertThat(mvc.post().uri("/shares")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"recommendationId": "bakery", "year": 2010}
                """))
            .hasStatus(HttpStatus.CONFLICT)
            .bodyJson()
            .extractingPath("$.code").isEqualTo("NOT_SHAREABLE");
    }

    @Test
    void 공유_링크의_추천_결과를_반환한다() {
        given(shareService.getShare("aB3dE5gH7j")).willReturn(new ShareResponse(
            "aB3dE5gH7j", "cafe", "카페 충장", 3, 1.3, List.of("GPT", "Claude", "Gemini"),
            2010, LocalDate.of(2026, 12, 28), 3, MatchStatus.DIFFERENT_STORE, 10L,
            new StoreResponse("Cafe 충장", "광주 동구 충장로 1", LocalDate.of(2012, 9, 1), null),
            List.of(new StoreResponse("충장다방", "광주 동구 충장로 1", LocalDate.of(1995, 3, 1), LocalDate.of(2012, 6, 30))),
            "AI 추천 맛집 '카페 충장', 2010년에 '충장다방' 있던 자리야. (광주 동구 충장로 1)"));

        assertThat(mvc.get().uri("/shares/{shareId}", "aB3dE5gH7j"))
            .hasStatusOk()
            .bodyJson()
            .isStrictlyEqualTo("""
                {
                  "shareId": "aB3dE5gH7j",
                  "recommendationId": "cafe",
                  "name": "카페 충장",
                  "mentionCount": 3,
                  "averageRank": 1.3,
                  "mentionedBy": ["GPT", "Claude", "Gemini"],
                  "year": 2010,
                  "measuredWeek": "2026-12-28",
                  "modelCount": 3,
                  "status": "DIFFERENT_STORE",
                  "placeId": 10,
                  "currentStore": {"name": "Cafe 충장", "address": "광주 동구 충장로 1", "openedOn": "2012-09-01", "closedOn": null},
                  "thenStores": [
                    {"name": "충장다방", "address": "광주 동구 충장로 1", "openedOn": "1995-03-01", "closedOn": "2012-06-30"}
                  ],
                  "message": "AI 추천 맛집 '카페 충장', 2010년에 '충장다방' 있던 자리야. (광주 동구 충장로 1)"
                }
                """);
    }

    @Test
    void 없는_공유_링크면_404를_JSON으로_반환한다() {
        given(shareService.getShare("missing")).willThrow(new WangNyeonException(ErrorCode.NOT_FOUND));

        assertThat(mvc.get().uri("/shares/{shareId}", "missing"))
            .hasStatus(HttpStatus.NOT_FOUND)
            .bodyJson()
            .extractingPath("$.code").isEqualTo("NOT_FOUND");
    }
}
