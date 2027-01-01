package com.wangnyeon.domain.recommendations.service;

import com.wangnyeon.domain.recommendations.client.GenRankClient;
import com.wangnyeon.domain.recommendations.client.dto.GenRankQuestionResultsResponse;
import com.wangnyeon.domain.recommendations.client.dto.GenRankQuestionResultsResponse.Entity;
import com.wangnyeon.domain.recommendations.client.dto.GenRankQuestionResultsResponse.Model;
import com.wangnyeon.domain.recommendations.client.dto.GenRankQuestionResultsResponse.Response;
import com.wangnyeon.domain.recommendations.config.GenRankProperties;
import com.wangnyeon.global.exception.ErrorCode;
import com.wangnyeon.global.exception.WangNyeonException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;

/**
 * GenRank 답변을 모아 추천 가게 목록으로 만든다.
 * GenRank 측정은 주 단위라 매 요청마다 부를 필요가 없고, 호출 한도(429)도 있어서 메모리에 캐시한다.
 * 갱신이 실패하면 가지고 있던 목록을 그대로 돌려주고 failureBackoff 뒤에 다시 시도한다.
 */
@Component
public class AiPickReader {

    private static final Logger log = LoggerFactory.getLogger(AiPickReader.class);

    private static final Comparator<AiPick> RECOMMENDATION_ORDER = Comparator
        .comparingInt(AiPick::mentionCount).reversed()
        .thenComparingDouble(AiPick::averageRank)
        .thenComparing(AiPick::name);

    private final GenRankClient client;
    private final GenRankProperties properties;
    private final Clock clock;

    private volatile Cached cached;
    private volatile Instant retryAt = Instant.MIN;
    private final ReentrantLock refreshLock = new ReentrantLock();

    public AiPickReader(GenRankClient client, GenRankProperties properties, Clock clock) {
        this.client = client;
        this.properties = properties;
        this.clock = clock;
    }

    public AiPicks read() {
        Cached current = cached;
        Instant now = clock.instant();
        if (current != null && current.isFresh(now)) {
            return current.picks();
        }
        if (current == null && now.isBefore(retryAt)) {
            throw new WangNyeonException(ErrorCode.EXTERNAL_API_UNAVAILABLE);
        }
        if (current == null) {
            // 돌려줄 목록이 없으니 첫 조회는 기다린다.
            refreshLock.lock();
        } else if (!refreshLock.tryLock()) {
            // 다른 요청이 갱신 중이면 기다리지 않고 가진 목록을 돌려준다.
            return current.picks();
        }
        try {
            return refresh();
        } finally {
            refreshLock.unlock();
        }
    }

    private AiPicks refresh() {
        Cached current = cached;
        Instant now = clock.instant();
        if (current != null && current.isFresh(now)) {
            return current.picks();
        }
        if (current == null && now.isBefore(retryAt)) {
            throw new WangNyeonException(ErrorCode.EXTERNAL_API_UNAVAILABLE);
        }
        try {
            AiPicks fresh = fetch();
            cached = new Cached(fresh, now.plus(properties.cacheTtl()));
            return fresh;
        } catch (RuntimeException e) {
            if (current == null) {
                retryAt = now.plus(properties.failureBackoff());
                throw new WangNyeonException(ErrorCode.EXTERNAL_API_UNAVAILABLE, e);
            }
            log.warn("GenRank 갱신 실패, {}주 측정 목록을 계속 씁니다: {}", current.picks().measuredWeek(), e.getMessage());
            cached = new Cached(current.picks(), now.plus(properties.failureBackoff()));
            return current.picks();
        }
    }

    private AiPicks fetch() {
        List<GenRankQuestionResultsResponse> results = new ArrayList<>();
        for (String slug : properties.questionSlugs()) {
            try {
                results.add(client.getQuestionResults(slug));
            } catch (RestClientException e) {
                // 질문 하나가 실패해도 나머지 질문으로 목록을 만든다.
                log.warn("GenRank 질문 조회 실패 slug={}: {}", slug, e.getMessage());
            }
        }
        if (results.isEmpty()) {
            throw new IllegalStateException("GenRank 질문을 하나도 가져오지 못했습니다. slugs=" + properties.questionSlugs());
        }
        return aggregate(results);
    }

    private AiPicks aggregate(List<GenRankQuestionResultsResponse> results) {
        Map<String, String> modelNames = new HashMap<>();
        Set<String> answeredModels = new HashSet<>();
        Map<String, Accumulator> byEntity = new LinkedHashMap<>();

        for (GenRankQuestionResultsResponse result : results) {
            for (Model model : result.models()) {
                modelNames.put(model.modelId(), model.name());
            }
            for (Response response : result.responses()) {
                if (!response.isOk() || response.modelId() == null) {
                    continue;
                }
                answeredModels.add(response.modelId());
                for (Entity entity : response.entities()) {
                    if (entity.isRankedAnswer()) {
                        byEntity.computeIfAbsent(entity.id(), id -> new Accumulator(id, entity.name()))
                            .add(response.modelId(), entity.rank());
                    }
                }
            }
        }

        List<AiPick> picks = byEntity.values().stream()
            .map(acc -> acc.toPick(modelNames))
            .sorted(RECOMMENDATION_ORDER)
            .limit(properties.limit())
            .toList();

        LocalDate measuredWeek = results.stream()
            .map(GenRankQuestionResultsResponse::weekStart)
            .filter(Objects::nonNull)
            .max(Comparator.naturalOrder())
            .orElse(null);

        return new AiPicks(measuredWeek, answeredModels.size(), picks);
    }

    private record Cached(AiPicks picks, Instant refreshAt) {
        boolean isFresh(Instant now) {
            return now.isBefore(refreshAt);
        }
    }

    private static final class Accumulator {
        private final String id;
        private final String name;
        // 같은 AI가 여러 질문에서 같은 가게를 꼽으면 가장 좋은 순위 하나만 센다.
        private final Map<String, Integer> bestRankByModel = new LinkedHashMap<>();

        private Accumulator(String id, String name) {
            this.id = id;
            this.name = name;
        }

        private void add(String modelId, int rank) {
            bestRankByModel.merge(modelId, rank, Math::min);
        }

        private AiPick toPick(Map<String, String> modelNames) {
            double averageRank = bestRankByModel.values().stream()
                .mapToInt(Integer::intValue)
                .average()
                .orElseThrow();
            List<String> mentionedBy = bestRankByModel.keySet().stream()
                .map(modelId -> modelNames.getOrDefault(modelId, modelId))
                .toList();
            return new AiPick(id, name, bestRankByModel.size(), averageRank, mentionedBy);
        }
    }
}
