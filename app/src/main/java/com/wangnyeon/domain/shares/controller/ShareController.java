package com.wangnyeon.domain.shares.controller;

import com.wangnyeon.domain.shares.dto.ShareCreateRequest;
import com.wangnyeon.domain.shares.dto.ShareCreateResponse;
import com.wangnyeon.domain.shares.dto.ShareResponse;
import com.wangnyeon.domain.shares.service.CreatedShare;
import com.wangnyeon.domain.shares.service.ShareService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/shares")
public class ShareController {
    private final ShareService shareService;

    public ShareController(ShareService shareService) {
        this.shareService = shareService;
    }

    // 새로 만들면 201, 같은 추천·연도·측정 주의 링크가 이미 있으면 200. 둘 다 Location을 준다.
    @PostMapping
    public ResponseEntity<ShareCreateResponse> create(@Valid @RequestBody ShareCreateRequest request) {
        CreatedShare share = shareService.create(request.recommendationId(), request.year());
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
            .path("/{shareId}")
            .buildAndExpand(share.shareId())
            .toUri();
        return ResponseEntity.status(share.created() ? HttpStatus.CREATED : HttpStatus.OK)
            .location(location)
            .body(new ShareCreateResponse(share.shareId()));
    }

    @GetMapping("/{shareId}")
    public ShareResponse getShare(@PathVariable String shareId) {
        return shareService.getShare(shareId);
    }
}
