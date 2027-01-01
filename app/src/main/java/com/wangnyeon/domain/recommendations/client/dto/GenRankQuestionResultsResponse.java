package com.wangnyeon.domain.recommendations.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GenRankQuestionResultsResponse(
    @JsonProperty("week_start") LocalDate weekStart,
    List<Model> models,
    List<Response> responses
) {
    public List<Model> models() {
        return models == null ? List.of() : models;
    }

    public List<Response> responses() {
        return responses == null ? List.of() : responses;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Model(
        @JsonProperty("model_id") String modelId,
        String name
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Response(
        @JsonProperty("model_id") String modelId,
        String status,
        List<Entity> entities
    ) {
        public boolean isOk() {
            return "ok".equals(status);
        }

        public List<Entity> entities() {
            return entities == null ? List.of() : entities;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Entity(
        String id,
        String name,
        Integer rank,
        String role
    ) {
        public boolean isRankedAnswer() {
            return id != null && name != null && rank != null && (role == null || "answer".equals(role));
        }
    }
}
