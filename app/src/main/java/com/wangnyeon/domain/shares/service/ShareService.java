package com.wangnyeon.domain.shares.service;

import com.wangnyeon.domain.recommendations.dto.RecommendationDetailResponse;
import com.wangnyeon.domain.recommendations.dto.StoreResponse;
import com.wangnyeon.domain.recommendations.service.RecommendationService;
import com.wangnyeon.domain.shares.dto.ShareResponse;
import com.wangnyeon.domain.shares.repository.ShareRepository;
import com.wangnyeon.domain.shares.repository.ShareSnapshot;
import com.wangnyeon.global.exception.ErrorCode;
import com.wangnyeon.global.exception.WangNyeonException;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class ShareService {

    private static final int MAX_ID_ATTEMPTS = 3;

    private final RecommendationService recommendationService;
    private final ShareRepository shareRepository;
    private final ShareIdGenerator shareIdGenerator;

    public ShareService(
        RecommendationService recommendationService,
        ShareRepository shareRepository,
        ShareIdGenerator shareIdGenerator
    ) {
        this.recommendationService = recommendationService;
        this.shareRepository = shareRepository;
        this.shareIdGenerator = shareIdGenerator;
    }

    public CreatedShare create(String recommendationId, int year) {
        // 연도 범위와 추천 id 검증은 추천 조회가 한다.
        RecommendationDetailResponse detail = recommendationService.getRecommendation(recommendationId, year);
        if (!detail.status().isLocated()) {
            // 위치를 정하지 못한 추천(AMBIGUOUS, UNMATCHED)은 보낼 문장이 없다.
            throw new WangNyeonException(ErrorCode.NOT_SHAREABLE);
        }
        Optional<String> existing = findExisting(detail);
        if (existing.isPresent()) {
            return new CreatedShare(existing.get(), false);
        }

        ShareSnapshot snapshot = toSnapshot(detail);
        for (int attempt = 0; attempt < MAX_ID_ATTEMPTS; attempt++) {
            String shareId = shareIdGenerator.generate();
            if (shareRepository.insertIfAbsent(shareId, snapshot)) {
                return new CreatedShare(shareId, true);
            }
            // 같은 추천을 동시에 공유하면 다른 요청이 먼저 넣었을 수 있다. 그게 아니면 id가 겹친 것이라 새 id로 다시 시도한다.
            existing = findExisting(detail);
            if (existing.isPresent()) {
                return new CreatedShare(existing.get(), false);
            }
        }
        throw new IllegalStateException("공유 링크 id를 %d번 만들었지만 모두 겹쳤습니다.".formatted(MAX_ID_ATTEMPTS));
    }

    public ShareResponse getShare(String shareId) {
        // 공유 링크는 저장한 결과만 읽으므로 GenRank가 응답하지 않아도 열린다.
        ShareSnapshot snapshot = shareRepository.findSnapshotById(shareId)
            .orElseThrow(() -> new WangNyeonException(ErrorCode.NOT_FOUND));
        return ShareResponse.of(shareId, snapshot);
    }

    private Optional<String> findExisting(RecommendationDetailResponse detail) {
        if (detail.measuredWeek() == null) {
            // 측정 주를 모르면 예전 링크와 결과가 같은지 알 수 없어서 늘 새로 만든다.
            return Optional.empty();
        }
        return shareRepository.findIdByKey(detail.id(), detail.year(), detail.measuredWeek());
    }

    private static ShareSnapshot toSnapshot(RecommendationDetailResponse detail) {
        return new ShareSnapshot(
            detail.id(),
            detail.name(),
            detail.mentionCount(),
            detail.averageRank(),
            detail.mentionedBy(),
            detail.year(),
            detail.measuredWeek(),
            detail.modelCount(),
            detail.status(),
            detail.placeId(),
            toSnapshotStore(detail.currentStore()),
            detail.thenStores().stream().map(ShareService::toSnapshotStore).toList(),
            detail.message()
        );
    }

    private static ShareSnapshot.Store toSnapshotStore(StoreResponse store) {
        return store == null ? null : new ShareSnapshot.Store(store.name(), store.address(), store.openedOn(), store.closedOn());
    }
}
