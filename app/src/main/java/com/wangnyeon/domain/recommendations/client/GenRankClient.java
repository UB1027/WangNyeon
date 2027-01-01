package com.wangnyeon.domain.recommendations.client;

import com.wangnyeon.domain.recommendations.client.dto.GenRankQuestionResultsResponse;
import com.wangnyeon.domain.recommendations.config.GenRankProperties;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class GenRankClient {
    private final RestClient restClient;
    private final GenRankProperties properties;

    public GenRankClient(@Qualifier("genRankRestClient") RestClient restClient, GenRankProperties properties) {
        this.restClient = restClient;
        this.properties = properties;
    }

    public GenRankQuestionResultsResponse getQuestionResults(String questionSlug) {
        GenRankQuestionResultsResponse body = restClient.get()
            .uri(uri -> uri.path("/questions/{slug}/results")
                .queryParam("language", properties.language())
                .queryParam("region_id", properties.regionId())
                .build(questionSlug))
            .retrieve()
            .body(GenRankQuestionResultsResponse.class);
        if (body == null) {
            throw new RestClientException("GenRank 응답 본문이 비어 있습니다. slug=" + questionSlug);
        }
        return body;
    }
}
