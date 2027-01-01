package com.wangnyeon.domain.recommendations.repository;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Repository
public class StoreRepository {

    private static final String STORE_COLUMNS = """
            s.id, s.place_id, s.name, s.name_key,
            COALESCE(p.road_address, p.lot_address) AS address,
            s.opened_on, s.closed_on
            """;

    private final JdbcClient jdbcClient;

    public StoreRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /**
     * 이름이 같은, 지금 영업 중인 가게를 찾는다. 이름 비교는 DB의 store_name_key()로 정규화해서 한다.
     * 정규화하면 빈 문자열이 되는 이름(기호만 있는 이름 등)은 아무 가게와도 맞추지 않는다.
     *
     * @return 입력한 이름 그대로를 키로, 맞는 가게 목록을 값으로 담는다. 맞는 가게가 없는 이름은 키가 없다.
     */
    public Map<String, List<StoreRow>> findOpenStoresByNames(Collection<String> names) {
        List<String> distinctNames = names.stream().distinct().toList();
        if (distinctNames.isEmpty()) {
            return Map.of();
        }
        return jdbcClient.sql("""
                        SELECT q.name AS query_name, %s
                        FROM unnest(CAST(ARRAY[:names] AS TEXT[])) AS q(name)
                        JOIN store s ON s.name_key = store_name_key(q.name) AND s.closed_on IS NULL
                        JOIN place p ON p.id = s.place_id
                        WHERE store_name_key(q.name) <> ''
                        ORDER BY q.name, s.opened_on, s.id
                        """.formatted(STORE_COLUMNS))
            .param("names", distinctNames)
            .query((rs, rowNum) -> Map.entry(rs.getString("query_name"), mapStore(rs)))
            .list()
            .stream()
            .collect(Collectors.groupingBy(
                Map.Entry::getKey,
                LinkedHashMap::new,
                Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
    }

    /**
     * 자리마다 지금까지 들어섰던 가게를 개업일 순으로 가져온다.
     */
    public Map<Long, List<StoreRow>> findStoresByPlaceIds(Collection<Long> placeIds) {
        List<Long> distinctPlaceIds = placeIds.stream().distinct().toList();
        if (distinctPlaceIds.isEmpty()) {
            return Map.of();
        }
        return jdbcClient.sql("""
                        SELECT %s
                        FROM store s
                        JOIN place p ON p.id = s.place_id
                        WHERE s.place_id IN (:placeIds)
                        ORDER BY s.place_id, s.opened_on, s.id
                        """.formatted(STORE_COLUMNS))
            .param("placeIds", distinctPlaceIds)
            .query((rs, rowNum) -> mapStore(rs))
            .list()
            .stream()
            .collect(Collectors.groupingBy(StoreRow::placeId, LinkedHashMap::new, Collectors.toList()));
    }

    private static StoreRow mapStore(ResultSet rs) throws SQLException {
        return new StoreRow(
            rs.getLong("id"),
            rs.getLong("place_id"),
            rs.getString("name"),
            rs.getString("name_key"),
            rs.getString("address"),
            rs.getObject("opened_on", LocalDate.class),
            rs.getObject("closed_on", LocalDate.class)
        );
    }
}
