package com.wangnyeon.domain.shares.repository;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.util.Optional;

@Repository
public class ShareRepository {

    private final JdbcClient jdbcClient;
    private final JsonMapper jsonMapper;

    public ShareRepository(JdbcClient jdbcClient, JsonMapper jsonMapper) {
        this.jdbcClient = jdbcClient;
        this.jsonMapper = jsonMapper;
    }

    /**
     * 공유 링크를 저장한다. id가 겹치거나 같은 추천·연도·측정 주의 링크가 이미 있으면 저장하지 않는다.
     * 측정 주가 NULL이면 같은 추천·연도라도 따로 저장한다.
     *
     * @return 저장했으면 true
     */
    public boolean insertIfAbsent(String shareId, ShareSnapshot snapshot) {
        int inserted = jdbcClient.sql("""
                        INSERT INTO share (id, recommendation_id, year, measured_week, snapshot)
                        VALUES (:id, :recommendationId, :year, :measuredWeek, CAST(:snapshot AS JSONB))
                        ON CONFLICT DO NOTHING
                        """)
            .param("id", shareId)
            .param("recommendationId", snapshot.recommendationId())
            .param("year", snapshot.year())
            .param("measuredWeek", snapshot.measuredWeek())
            .param("snapshot", jsonMapper.writeValueAsString(snapshot))
            .update();
        return inserted == 1;
    }

    public Optional<String> findIdByKey(String recommendationId, int year, LocalDate measuredWeek) {
        return jdbcClient.sql("""
                        SELECT id
                        FROM share
                        WHERE recommendation_id = :recommendationId
                          AND year = :year
                          AND measured_week = :measuredWeek
                        """)
            .param("recommendationId", recommendationId)
            .param("year", year)
            .param("measuredWeek", measuredWeek)
            .query(String.class)
            .optional();
    }

    public Optional<ShareSnapshot> findSnapshotById(String shareId) {
        return jdbcClient.sql("""
                        SELECT snapshot
                        FROM share
                        WHERE id = :id
                        """)
            .param("id", shareId)
            .query((rs, rowNum) -> jsonMapper.readValue(rs.getString("snapshot"), ShareSnapshot.class))
            .optional();
    }
}
