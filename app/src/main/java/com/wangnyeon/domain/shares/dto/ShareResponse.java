package com.wangnyeon.domain.shares.dto;

import com.wangnyeon.domain.recommendations.dto.MatchStatus;
import com.wangnyeon.domain.recommendations.dto.StoreResponse;
import com.wangnyeon.domain.shares.repository.ShareSnapshot;

import java.time.LocalDate;
import java.util.List;

public record ShareResponse(
    String shareId,
    String recommendationId,
    String name,
    int mentionCount,
    double averageRank,
    List<String> mentionedBy,
    int year,
    LocalDate measuredWeek,
    int modelCount,
    MatchStatus status,
    Long placeId,
    StoreResponse currentStore,
    List<StoreResponse> thenStores,
    String message
) {
    public static ShareResponse of(String shareId, ShareSnapshot snapshot) {
        return new ShareResponse(
            shareId,
            snapshot.recommendationId(),
            snapshot.name(),
            snapshot.mentionCount(),
            snapshot.averageRank(),
            snapshot.mentionedBy(),
            snapshot.year(),
            snapshot.measuredWeek(),
            snapshot.modelCount(),
            snapshot.status(),
            snapshot.placeId(),
            toStoreResponse(snapshot.currentStore()),
            snapshot.thenStores().stream().map(ShareResponse::toStoreResponse).toList(),
            snapshot.message()
        );
    }

    private static StoreResponse toStoreResponse(ShareSnapshot.Store store) {
        return store == null ? null : new StoreResponse(store.name(), store.address(), store.openedOn(), store.closedOn());
    }
}
