package com.wangnyeon.domain.places.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

// StoreRepositoryTest와 같이 실제 PostgreSQL 스키마로 검증하고, 실제 데이터와 겹치지 않는 주소를 쓴 뒤 롤백한다.
@SpringBootTest
@Transactional
class PlaceRepositoryTest {

    @Autowired
    private PlaceRepository placeRepository;

    @Autowired
    private JdbcClient jdbcClient;

    private long placeId;
    private long emptyPlaceId;

    @BeforeEach
    void setUp() {
        placeId = insertPlace("왕년테스트시 가동 1", "왕년테스트시 가로 1");
        emptyPlaceId = insertPlace("왕년테스트시 나동 2", null);
        long otherPlaceId = insertPlace("왕년테스트시 다동 3", null);

        // 넣는 순서와 개업일 순서를 일부러 다르게 둔다.
        insertStore("WN-PLACE-1", placeId, "Cafe 왕년테스트", "2012-09-01", null);
        insertStore("WN-PLACE-2", placeId, "왕년테스트다방", "1995-03-01", "2012-06-30");
        insertStore("WN-PLACE-3", placeId, "왕년테스트분식", "1995-03-01", "1996-01-31");
        insertStore("WN-PLACE-4", otherPlaceId, "다른자리식당", "2000-01-01", null);
    }

    @Test
    void 자리를_id로_찾는다() {
        assertThat(placeRepository.findById(placeId))
            .hasValue(new PlaceRow(placeId, "왕년테스트시 가로 1", "왕년테스트시 가동 1"));
    }

    @Test
    void 도로명_주소가_없는_자리는_null로_돌려준다() {
        assertThat(placeRepository.findById(emptyPlaceId))
            .get()
            .extracting(PlaceRow::roadAddress)
            .isNull();
    }

    @Test
    void 없는_자리는_빈_값을_돌려준다() {
        long missingId = jdbcClient.sql("SELECT COALESCE(MAX(id), 0) + 1 FROM place").query(Long.class).single();

        assertThat(placeRepository.findById(missingId)).isEmpty();
    }

    @Test
    void 자리의_가게를_개업일_순으로_가져오고_같은_날이면_먼저_들어온_기록이_앞이다() {
        assertThat(placeRepository.findStoresByPlaceId(placeId))
            .extracting(PlaceStoreRow::name)
            .containsExactly("왕년테스트다방", "왕년테스트분식", "Cafe 왕년테스트");
    }

    @Test
    void 가게_기간을_그대로_담는다() {
        assertThat(placeRepository.findStoresByPlaceId(placeId).getFirst())
            .satisfies(store -> {
                assertThat(store.openedOn()).isEqualTo(LocalDate.of(1995, 3, 1));
                assertThat(store.closedOn()).isEqualTo(LocalDate.of(2012, 6, 30));
            });
    }

    @Test
    void 가게가_없는_자리는_빈_목록을_돌려준다() {
        assertThat(placeRepository.findStoresByPlaceId(emptyPlaceId)).isEmpty();
    }

    private long insertPlace(String lotAddress, String roadAddress) {
        return jdbcClient.sql("INSERT INTO place (lot_address, road_address) VALUES (:lot, :road) RETURNING id")
            .param("lot", lotAddress)
            .param("road", roadAddress)
            .query(Long.class)
            .single();
    }

    private void insertStore(String managementNo, long placeId, String name, String openedOn, String closedOn) {
        jdbcClient.sql("""
                INSERT INTO store (management_no, place_id, name, opened_on, closed_on)
                VALUES (:no, :placeId, :name, :openedOn, :closedOn)
                """)
            .param("no", managementNo)
            .param("placeId", placeId)
            .param("name", name)
            .param("openedOn", LocalDate.parse(openedOn))
            .param("closedOn", closedOn == null ? null : LocalDate.parse(closedOn))
            .update();
    }
}
