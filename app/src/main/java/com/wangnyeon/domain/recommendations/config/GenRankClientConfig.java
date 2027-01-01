package com.wangnyeon.domain.recommendations.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;

@Configuration
public class GenRankClientConfig {

    private static final Logger log = LoggerFactory.getLogger(GenRankClientConfig.class);

    @Bean
    public RestClient genRankRestClient(RestClient.Builder builder, GenRankProperties properties) {
        if (!properties.hasApiKey()) {
            log.warn("wangnyeon.genrank.api-key(GENRANK_KEY)가 비어 있습니다. 추천 조회가 실패합니다.");
        }
        HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(properties.connectTimeout())
            .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());

        builder.requestFactory(requestFactory);
        applyDefaults(builder, properties);
        return builder.build();
    }

    private static void applyDefaults(RestClient.Builder builder, GenRankProperties properties) {
        builder.baseUrl(properties.baseUrl())
            .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
        if (properties.hasApiKey()) {
            builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.apiKey());
        }
    }
}
