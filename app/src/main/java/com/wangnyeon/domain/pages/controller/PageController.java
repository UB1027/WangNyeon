package com.wangnyeon.domain.pages.controller;

import com.wangnyeon.domain.shares.dto.ShareResponse;
import com.wangnyeon.domain.shares.service.ShareService;
import com.wangnyeon.domain.years.dto.YearRangeResponse;
import com.wangnyeon.domain.years.service.YearService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 화면은 한 페이지다. 공유 링크로 열면 같은 페이지 맨 위에 친구가 보낸 문장만 더 보여 준다.
 * 공유 링크 주소를 /shares/{id}(JSON API)와 나눈 건 단톡방 미리보기(OG 태그)를 서버가 그려야 해서다.
 */
@Controller
public class PageController {

    // 처음 열었을 때 고르는 해. 범위를 벗어나면 가장 가까운 끝으로 맞춘다.
    private static final int DEFAULT_YEAR = 2010;

    private final YearService yearService;
    private final ShareService shareService;

    public PageController(YearService yearService, ShareService shareService) {
        this.yearService = yearService;
        this.shareService = shareService;
    }

    // ?year=2009로 열면 그 해를 고른 채로 연다. 화면에서 해를 바꾸면 스크립트가 주소창의 year를 바꿔 둔다.
    @GetMapping("/")
    public String home(@RequestParam(required = false) Integer year, Model model) {
        addYearRange(model, year == null ? DEFAULT_YEAR : year);
        return "index";
    }

    @GetMapping("/s/{shareId}")
    public String share(@PathVariable String shareId, Model model) {
        // 없는 링크면 NOT_FOUND를 던지고, GlobalExceptionHandler가 error/business 화면으로 보낸다.
        ShareResponse share = shareService.getShare(shareId);
        model.addAttribute("share", share);
        addYearRange(model, share.year());
        return "index";
    }

    private void addYearRange(Model model, int preferredYear) {
        YearRangeResponse range = yearService.getYearRange();
        model.addAttribute("minYear", range.minYear());
        model.addAttribute("maxYear", range.maxYear());
        model.addAttribute("initialYear", Math.clamp(preferredYear, range.minYear(), range.maxYear()));
    }
}
