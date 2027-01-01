package com.wangnyeon.domain.recommendations.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

// Flyway로 만든 실제 스키마와 store_name_key()를 검증해야 해서 PostgreSQL에 붙는다. (CI는 postgres 서비스 컨테이너)
// 인허가 데이터를 넣은 로컬 DB에서도 돌 수 있게 실제와 겹치지 않는 이름·주소를 쓰고, 테스트마다 롤백한다.
@SpringBootTest
@Transactional
class StoreRepositoryTest {

    @Autowired
    private StoreRepository storeRepository;

    @Autowired
    private JdbcClient jdbcClient;

    private long cafePlaceId;
    private long bakeryPlaceA;
    private long bakeryPlaceB;

    @BeforeEach
    void setUp() {
        cafePlaceId = insertPlace("왕년테스트시 가동 1", "왕년테스트시 가로 1");
        bakeryPlaceA = insertPlace("왕년테스트시 나동 2", null);
        bakeryPlaceB = insertPlace("왕년테스트시 다동 3", "왕년테스트시 다로 3");

        insertStore("WN-TEST-1", cafePlaceId, "왕년테스트다방", "1995-03-01", "2012-06-30");
        insertStore("WN-TEST-2", cafePlaceId, "Cafe 왕년테스트 (본점)", "2012-09-01", null);
        insertStore("WN-TEST-3", bakeryPlaceA, "왕년테스트제과", "2000-01-01", null);
        insertStore("WN-TEST-4", bakeryPlaceB, "왕년테스트 제과", "2003-01-01", null);
        insertStore("WN-TEST-5", bakeryPlaceB, "!!!", "2005-01-01", null);
    }

    @Test
    void 이름을_정규화해서_영업_중인_가게를_찾는다() {
        Map<String, List<StoreRow>> result = storeRepository.findOpenStoresByNames(List.of("CAFE 왕년테스트(본점)", "왕년테스트제과"));

        assertThat(result.get("CAFE 왕년테스트(본점)"))
            .singleElement()
            .satisfies(store -> {
                assertThat(store.name()).isEqualTo("Cafe 왕년테스트 (본점)");
                assertThat(store.nameKey()).isEqualTo("cafe왕년테스트본점");
                assertThat(store.placeId()).isEqualTo(cafePlaceId);
                assertThat(store.address()).isEqualTo("왕년테스트시 가로 1");
                assertThat(store.openedOn()).isEqualTo(LocalDate.of(2012, 9, 1));
                assertThat(store.closedOn()).isNull();
            });
        assertThat(result.get("왕년테스트제과"))
            .extracting(StoreRow::placeId)
            .containsExactly(bakeryPlaceA, bakeryPlaceB);
    }

    @Test
    void 폐업한_가게와는_맞추지_않는다() {
        assertThat(storeRepository.findOpenStoresByNames(List.of("왕년테스트다방"))).isEmpty();
    }

    @Test
    void 정규화하면_빈_이름은_아무_가게와도_맞추지_않는다() {
        assertThat(storeRepository.findOpenStoresByNames(List.of("★☆"))).isEmpty();
    }

    @Test
    void 도로명_주소가_없으면_지번_주소를_쓴다() {
        assertThat(storeRepository.findOpenStoresByNames(List.of("왕년테스트제과")).get("왕년테스트제과"))
            .filteredOn(store -> store.placeId() == bakeryPlaceA)
            .singleElement()
            .extracting(StoreRow::address)
            .isEqualTo("왕년테스트시 나동 2");
    }

    @Test
    void 이름이나_자리가_비어_있으면_조회하지_않는다() {
        assertThat(storeRepository.findOpenStoresByNames(List.of())).isEmpty();
        assertThat(storeRepository.findStoresByPlaceIds(List.of())).isEmpty();
    }

    @Test
    void 자리마다_가게_이력을_개업일_순으로_가져온다() {
        Map<Long, List<StoreRow>> result = storeRepository.findStoresByPlaceIds(List.of(cafePlaceId, bakeryPlaceB));

        assertThat(result.get(cafePlaceId)).extracting(StoreRow::name).containsExactly("왕년테스트다방", "Cafe 왕년테스트 (본점)");
        assertThat(result.get(bakeryPlaceB)).extracting(StoreRow::name).containsExactly("왕년테스트 제과", "!!!");
        assertThat(result).doesNotContainKey(bakeryPlaceA);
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

    @Test
    void 법인_표기를_빼고_이름을_맞춘다() {
        long placeId = insertPlace("왕년테스트시 라동 4", null);
        insertStore("WN-TEST-6", placeId, "(주)왕년테스트식당", "2010-01-01", null);

        assertThat(storeRepository.findOpenStoresByNames(List.of("왕년테스트식당")))
            .containsKey("왕년테스트식당");
    }
}
