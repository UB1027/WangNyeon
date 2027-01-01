package com.wangnyeon.domain.recommendations.service;

import com.wangnyeon.domain.recommendations.dto.MatchStatus;
import com.wangnyeon.domain.recommendations.dto.RecommendationDetailResponse;
import com.wangnyeon.domain.recommendations.dto.RecommendationListResponse;
import com.wangnyeon.domain.recommendations.dto.RecommendationSummaryResponse;
import com.wangnyeon.domain.recommendations.dto.StoreResponse;
import com.wangnyeon.domain.recommendations.repository.StoreRepository;
import com.wangnyeon.domain.recommendations.repository.StoreRow;
import com.wangnyeon.domain.years.dto.YearRangeResponse;
import com.wangnyeon.domain.years.service.YearService;
import com.wangnyeon.global.exception.ErrorCode;
import com.wangnyeon.global.exception.WangNyeonException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class RecommendationService {

    private static final Logger log = LoggerFactory.getLogger(RecommendationService.class);

    private final AiPickReader aiPickReader;
    private final StoreRepository storeRepository;
    private final YearService yearService;

    public RecommendationService(AiPickReader aiPickReader, StoreRepository storeRepository, YearService yearService) {
        this.aiPickReader = aiPickReader;
        this.storeRepository = storeRepository;
        this.yearService = yearService;
    }

    public RecommendationListResponse getRecommendations(int year) {
        validateYear(year);
        AiPicks aiPicks = aiPickReader.read();
        List<RecommendationSummaryResponse> recommendations = resolve(aiPicks.picks(), year).stream()
            .map(RecommendationService::toSummary)
            .toList();
        return new RecommendationListResponse(year, aiPicks.measuredWeek(), aiPicks.modelCount(), recommendations);
    }

    public RecommendationDetailResponse getRecommendation(String recommendationId, int year) {
        validateYear(year);
        AiPicks aiPicks = aiPickReader.read();
        // GenRank 측정 주가 바뀌면 지난주 추천 id는 목록에서 빠질 수 있다.
        AiPick pick = aiPicks.find(recommendationId)
            .orElseThrow(() -> new WangNyeonException(ErrorCode.NOT_FOUND));
        Resolved resolved = resolve(List.of(pick), year).getFirst();
        return new RecommendationDetailResponse(
            pick.id(),
            pick.name(),
            pick.mentionCount(),
            roundRank(pick.averageRank()),
            pick.mentionedBy(),
            year,
            aiPicks.measuredWeek(),
            aiPicks.modelCount(),
            resolved.status(),
            resolved.placeId(),
            toStoreResponse(resolved.current()),
            toStoreResponses(resolved.thenStores()),
            resolved.message(),
            toStoreResponses(resolved.placeHistory())
        );
    }

    private void validateYear(int year) {
        YearRangeResponse range = yearService.getYearRange();
        if (year < range.minYear() || year > range.maxYear()) {
            throw new WangNyeonException(ErrorCode.INVALID_INPUT);
        }
    }

    private List<Resolved> resolve(List<AiPick> picks, int year) {
        if (picks.isEmpty()) {
            return List.of();
        }
        Map<String, List<StoreRow>> openStoresByName = storeRepository.findOpenStoresByNames(
            picks.stream().map(AiPick::name).toList());
        List<Located> located = picks.stream()
            .map(pick -> locate(pick, openStoresByName.getOrDefault(pick.name(), List.of())))
            .toList();

        Set<Long> placeIds = located.stream()
            .filter(Located::isLocated)
            .map(it -> it.current().placeId())
            .collect(Collectors.toSet());
        Map<Long, List<StoreRow>> storesByPlace = storeRepository.findStoresByPlaceIds(placeIds);

        return located.stream()
            .map(it -> it.isLocated()
                ? Resolved.located(it.pick(), it.current(), storesByPlace.getOrDefault(it.current().placeId(), List.of()), year)
                : Resolved.unlocated(it.pick(), it.status()))
            .toList();
    }

    private static Located locate(AiPick pick, List<StoreRow> candidates) {
        long placeCount = candidates.stream().mapToLong(StoreRow::placeId).distinct().count();
        if (placeCount == 0) {
            log.debug("영업 중인 가게와 이름이 맞지 않는 추천: {}", pick.name());
            return new Located(pick, null, MatchStatus.UNMATCHED);
        }
        if (placeCount > 1) {
            log.debug("같은 이름 가게가 {}곳이라 위치를 정할 수 없는 추천: {}", placeCount, pick.name());
            return new Located(pick, null, MatchStatus.AMBIGUOUS);
        }
        // 한 자리에 같은 이름 영업 중 기록이 여럿이면 가장 먼저 연 기록을 쓴다. (쿼리가 개업일 순으로 준다)
        return new Located(pick, candidates.getFirst(), null);
    }

    private static RecommendationSummaryResponse toSummary(Resolved resolved) {
        AiPick pick = resolved.pick();
        return new RecommendationSummaryResponse(
            pick.id(),
            pick.name(),
            pick.mentionCount(),
            roundRank(pick.averageRank()),
            resolved.status(),
            resolved.placeId(),
            toStoreResponse(resolved.current()),
            toStoreResponses(resolved.thenStores()),
            resolved.message()
        );
    }

    private static StoreResponse toStoreResponse(StoreRow row) {
        return row == null ? null : StoreResponse.from(row);
    }

    private static List<StoreResponse> toStoreResponses(List<StoreRow> rows) {
        return rows.stream().map(StoreResponse::from).toList();
    }

    private static double roundRank(double averageRank) {
        return Math.round(averageRank * 10) / 10.0;
    }

    private record Located(AiPick pick, StoreRow current, MatchStatus status) {
        boolean isLocated() {
            return current != null;
        }
    }

    private record Resolved(
        AiPick pick,
        MatchStatus status,
        StoreRow current,
        List<StoreRow> thenStores,
        List<StoreRow> placeHistory,
        String message
    ) {
        static Resolved located(AiPick pick, StoreRow current, List<StoreRow> placeHistory, int year) {
            ThenStoreMatch match = ThenStoreMatch.of(current, placeHistory, year);
            return new Resolved(pick, match.status(), current, match.thenStores(), placeHistory,
                ShareMessage.of(pick, current, match, year));
        }

        static Resolved unlocated(AiPick pick, MatchStatus status) {
            return new Resolved(pick, status, null, List.of(), List.of(), null);
        }

        Long placeId() {
            return current == null ? null : current.placeId();
        }
    }
}
