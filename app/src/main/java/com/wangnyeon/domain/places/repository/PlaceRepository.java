package com.wangnyeon.domain.places.repository;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class PlaceRepository {

    private final JdbcClient jdbcClient;

    public PlaceRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public Optional<PlaceRow> findById(long placeId) {
        return jdbcClient.sql("""
                        SELECT id, lot_address, road_address
                        FROM place
                        WHERE id = :placeId
                        """)
            .param("placeId", placeId)
            .query((rs, rowNum) -> new PlaceRow(
                rs.getLong("id"),
                rs.getString("lot_address"),
                rs.getString("road_address")))
            .optional();
    }

    public List<PlaceStoreRow> findStoresByPlaceId(long placeId) {
        return jdbcClient.sql("""
                        SELECT id, name, opened_on, closed_on
                        FROM store
                        WHERE place_id = :placeId
                        ORDER BY opened_on, id
                        """)
            .param("placeId", placeId)
            .query((rs, rowNum) -> new PlaceStoreRow(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getObject("opened_on", LocalDate.class),
                rs.getObject("closed_on", LocalDate.class)))
            .list();
    }
}
