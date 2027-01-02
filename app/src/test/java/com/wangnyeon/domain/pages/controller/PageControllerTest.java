package com.wangnyeon.domain.pages.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.wangnyeon.domain.recommendations.dto.MatchStatus;
import com.wangnyeon.domain.recommendations.dto.StoreResponse;
import com.wangnyeon.domain.shares.dto.ShareResponse;
import com.wangnyeon.domain.shares.service.ShareService;
import com.wangnyeon.domain.years.dto.YearRangeResponse;
import com.wangnyeon.domain.years.service.YearService;
import com.wangnyeon.global.exception.ErrorCode;
import com.wangnyeon.global.exception.WangNyeonException;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@WebMvcTest(PageController.class)
class PageControllerTest {

    private static final String MESSAGE = "AI 추천 맛집 '대인동 국밥집', 2009년에 '충장다방' 있던 자리야. (광주광역시 동구 금남로 245)";

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private YearService yearService;

    @MockitoBean
    private ShareService shareService;

    @BeforeEach
    void setUp() {
        given(yearService.getYearRange()).willReturn(new YearRangeResponse(1990, 2027));
    }

    @Test
    void 처음_열면_기본_연도로_한_페이지를_그린다() {
        assertThat(mvc.get().uri("/"))
            .hasStatusOk()
            .hasViewName("index")
            .model()
            .containsEntry("minYear", 1990)
            .containsEntry("maxYear", 2027)
            .containsEntry("initialYear", 2010)
            .doesNotContainKey("share");
    }

    @Test
    void year로_연_해를_고른_채로_연다() {
        assertThat(mvc.get().uri("/").param("year", "1995"))
            .hasStatusOk()
            .model()
            .containsEntry("initialYear", 1995);
    }

    @Test
    void 범위를_벗어난_해는_가장_가까운_끝으로_맞춘다() {
        assertThat(mvc.get().uri("/").param("year", "3000"))
            .hasStatusOk()
            .model()
            .containsEntry("initialYear", 2027);
    }

    @Test
    void 공유_링크로_열면_같은_페이지_맨_위에_친구가_보낸_문장을_보여_준다() {
        given(shareService.getShare("aB3dE5gH7j")).willReturn(share(2009));

        assertThat(mvc.get().uri("/s/{shareId}", "aB3dE5gH7j"))
            .hasStatusOk()
            .hasViewName("index")
            .bodyText()
            .contains("친구가 보낸 문장 · 2009년 기준")
            .contains("대인동 국밥집")
            .contains("property=\"og:description\"");
    }

    @Test
    void 공유_링크로_열면_공유한_해를_고른_채로_연다() {
        given(shareService.getShare("aB3dE5gH7j")).willReturn(share(2009));

        assertThat(mvc.get().uri("/s/{shareId}", "aB3dE5gH7j"))
            .model()
            .containsEntry("initialYear", 2009);
    }

    @Test
    void 없는_공유_링크는_404_화면을_보여_준다() {
        given(shareService.getShare("missing")).willThrow(new WangNyeonException(ErrorCode.NOT_FOUND));

        assertThat(mvc.get().uri("/s/{shareId}", "missing"))
            .hasStatus(HttpStatus.NOT_FOUND)
            .hasViewName("error/business")
            .bodyText()
            .contains("찾으시는 정보가 없어요.");
    }

    private static ShareResponse share(int year) {
        StoreResponse current = new StoreResponse("대인동 국밥집", "광주광역시 동구 금남로 245", LocalDate.of(2016, 2, 1), null);
        StoreResponse then = new StoreResponse("충장다방", "광주광역시 동구 금남로 245", LocalDate.of(2003, 4, 1), LocalDate.of(2014, 9, 30));
        return new ShareResponse(
            "aB3dE5gH7j", "daein-gukbap", "대인동 국밥집", 5, 1.8, List.of("ChatGPT", "Gemini"),
            year, LocalDate.of(2026, 12, 28), 6, MatchStatus.DIFFERENT_STORE, 10L, current, List.of(then), MESSAGE);
    }
}
