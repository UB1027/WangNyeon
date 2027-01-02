package com.wangnyeon.domain.places.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

// V4의 reload_localdata()와 V5의 TRUNCATE 금지를 실제 PostgreSQL 스키마로 검증한다.
// 인허가 데이터를 넣은 로컬 DB에서도 돌 수 있게 실제와 겹치지 않는 주소·관리번호를 쓰고, 테스트마다 롤백한다.
@SpringBootTest
@Transactional
class LocaldataReloadTest {

    private static final String LOT_A = "왕년테스트시 재적재동 1";
    private static final String LOT_B = "왕년테스트시 재적재동 2";

    @Autowired
    private JdbcClient jdbcClient;

    @BeforeEach
    void setUp() {
        // 적재를 기다리던 실제 기록이 테스트 결과에 섞이지 않게 비운다. 롤백되므로 실제 대기 기록은 그대로 남는다.
        jdbcClient.sql("DELETE FROM localdata_staging").update();
    }

    @Test
    void 다시_적재해도_자리와_가게_id가_그대로다() {
        stage("WN-RELOAD-1", LOT_A, "왕년테스트시 재적재로 1", "왕년테스트다방", "1995-03-01", null);
        stage("WN-RELOAD-2", LOT_B, null, "왕년테스트분식", "2001-05-01", null);
        reload();
        long placeId = placeId(LOT_A);
        long storeId = storeId("WN-RELOAD-1");

        // 다음 적재는 순서가 다르고, 있던 가게가 폐업했고, 같은 자리에 새 가게가 들어왔다.
        stage("WN-RELOAD-3", LOT_A, "왕년테스트시 재적재로 1", "왕년테스트카페", "2012-09-01", null);
        stage("WN-RELOAD-1", LOT_A, "왕년테스트시 재적재로 1", "왕년테스트다방", "1995-03-01", "2012-06-30");
        reload();

        assertThat(placeId(LOT_A)).isEqualTo(placeId);
        assertThat(storeId("WN-RELOAD-1")).isEqualTo(storeId);
        assertThat(closedOn("WN-RELOAD-1")).isEqualTo(LocalDate.of(2012, 6, 30));
        assertThat(managementNosAt(placeId)).containsExactly("WN-RELOAD-1", "WN-RELOAD-3");
    }

    @Test
    void 이번_적재에_없는_자리와_가게는_지우지_않는다() {
        stage("WN-RELOAD-1", LOT_A, null, "왕년테스트다방", "1995-03-01", null);
        stage("WN-RELOAD-2", LOT_B, null, "왕년테스트분식", "2001-05-01", "2010-12-31");
        reload();
        long placeId = placeId(LOT_B);

        stage("WN-RELOAD-1", LOT_A, null, "왕년테스트다방", "1995-03-01", null);
        reload();

        assertThat(placeId(LOT_B)).isEqualTo(placeId);
        assertThat(managementNosAt(placeId)).containsExactly("WN-RELOAD-2");
    }

    @Test
    void 도로명_주소가_빠진_적재는_기존_도로명_주소를_지우지_않는다() {
        stage("WN-RELOAD-1", LOT_A, "왕년테스트시 재적재로 1", "왕년테스트다방", "1995-03-01", null);
        reload();

        stage("WN-RELOAD-1", LOT_A, " ", "왕년테스트다방", "1995-03-01", null);
        reload();

        assertThat(roadAddress(LOT_A)).isEqualTo("왕년테스트시 재적재로 1");
    }

    @Test
    void 키가_비었거나_기간이_뒤집힌_기록은_건너뛰고_나머지는_넣는다() {
        stage("WN-RELOAD-1", LOT_A, null, "왕년테스트다방", "1995-03-01", null);
        stage("WN-RELOAD-BLANK", "  ", null, "왕년테스트빈지번", "2000-01-01", null);
        stage(null, LOT_B, null, "왕년테스트관리번호없음", "2000-01-01", null);
        stage("WN-RELOAD-NO-OPEN", LOT_B, null, "왕년테스트개업일없음", null, null);
        stage("WN-RELOAD-REVERSED", LOT_B, null, "왕년테스트기간뒤집힘", "2010-01-01", "2009-01-01");

        reload();

        assertThat(count("SELECT count(*) FROM store WHERE management_no LIKE 'WN-RELOAD-%'")).isEqualTo(1);
        assertThat(placeExists(LOT_B)).isFalse();
    }

    @Test
    void 같은_관리번호가_여러_번_들어오면_나중에_넣은_기록을_쓴다() {
        stage("WN-RELOAD-1", LOT_A, null, "왕년테스트다방", "1995-03-01", null);
        stage("WN-RELOAD-1", LOT_A, null, "왕년테스트다방", "1995-03-01", "2012-06-30");

        reload();

        assertThat(closedOn("WN-RELOAD-1")).isEqualTo(LocalDate.of(2012, 6, 30));
    }

    @Test
    void 적재가_끝나면_대기_테이블을_비운다() {
        stage("WN-RELOAD-1", LOT_A, null, "왕년테스트다방", "1995-03-01", null);

        reload();

        assertThat(count("SELECT count(*) FROM localdata_staging")).isZero();
    }

    @Test
    void 키의_앞뒤_공백과_연속_공백이_달라도_같은_자리와_가게로_본다() {
        stage("WN-RELOAD-1", LOT_A, null, "왕년테스트다방", "1995-03-01", null);
        reload();
        long placeId = placeId(LOT_A);
        long storeId = storeId("WN-RELOAD-1");

        stage(" WN-RELOAD-1 ", "  " + LOT_A.replace(" ", "  ") + " ", null, "왕년테스트다방", "1995-03-01", "2012-06-30");
        reload();

        assertThat(placeId(LOT_A)).isEqualTo(placeId);
        assertThat(storeId("WN-RELOAD-1")).isEqualTo(storeId);
        assertThat(closedOn("WN-RELOAD-1")).isEqualTo(LocalDate.of(2012, 6, 30));
        assertThat(managementNosAt(placeId)).containsExactly("WN-RELOAD-1");
    }

    @Test
    void 컬럼_길이를_넘는_기록은_건너뛰고_나머지는_넣는다() {
        stage("WN-RELOAD-1", LOT_A, null, "왕년테스트다방", "1995-03-01", null);
        stage("WN-RELOAD-LONG-NAME", LOT_B, null, "가".repeat(201), "2000-01-01", null);
        stage("WN-RELOAD-LONG-ROAD", LOT_B, "가".repeat(201), "왕년테스트긴도로명", "2000-01-01", null);
        stage("WN-RELOAD-" + "9".repeat(41), LOT_B, null, "왕년테스트긴관리번호", "2000-01-01", null);

        reload();

        assertThat(count("SELECT count(*) FROM store WHERE management_no LIKE 'WN-RELOAD-%'")).isEqualTo(1);
        assertThat(placeExists(LOT_B)).isFalse();
    }

    @Test
    void 같은_적재에서_관리번호의_예전_주소로는_자리를_만들지_않는다() {
        stage("WN-RELOAD-1", LOT_A, null, "왕년테스트다방", "1995-03-01", null);
        stage("WN-RELOAD-1", LOT_B, null, "왕년테스트다방", "1995-03-01", null);

        reload();

        assertThat(placeExists(LOT_A)).isFalse();
        assertThat(managementNosAt(placeId(LOT_B))).containsExactly("WN-RELOAD-1");
    }

    @Test
    void 가게_주소가_바뀌면_새_자리로_옮기고_원래_자리는_남긴다() {
        stage("WN-RELOAD-1", LOT_A, null, "왕년테스트다방", "1995-03-01", null);
        reload();
        long storeId = storeId("WN-RELOAD-1");
        long oldPlaceId = placeId(LOT_A);

        stage("WN-RELOAD-1", LOT_B, null, "왕년테스트다방", "1995-03-01", null);
        reload();

        assertThat(storeId("WN-RELOAD-1")).isEqualTo(storeId);
        assertThat(managementNosAt(placeId(LOT_B))).containsExactly("WN-RELOAD-1");
        assertThat(placeId(LOT_A)).isEqualTo(oldPlaceId);
        assertThat(managementNosAt(oldPlaceId)).isEmpty();
    }

    // TRUNCATE가 실패하면 트랜잭션이 중단되므로 테스트마다 한 문장만 실행한다.
    // place만 TRUNCATE하면 외래 키 검사에서 먼저 실패하므로 store와 함께 비운다.
    @Test
    void 자리와_가게는_함께_TRUNCATE할_수_없다() {
        assertThatThrownBy(() -> jdbcClient.sql("TRUNCATE place, store").update())
            .rootCause()
            .hasMessageContaining("place 테이블은 TRUNCATE할 수 없습니다");
    }

    @Test
    void 가게만_TRUNCATE할_수도_없다() {
        assertThatThrownBy(() -> jdbcClient.sql("TRUNCATE store").update())
            .rootCause()
            .hasMessageContaining("store 테이블은 TRUNCATE할 수 없습니다");
    }

    private void stage(String managementNo, String lotAddress, String roadAddress, String name, String openedOn,
                       String closedOn) {
        jdbcClient.sql("""
                INSERT INTO localdata_staging (management_no, lot_address, road_address, name, opened_on, closed_on)
                VALUES (:no, :lot, :road, :name, :openedOn, :closedOn)
                """)
            .param("no", managementNo)
            .param("lot", lotAddress)
            .param("road", roadAddress)
            .param("name", name)
            .param("openedOn", openedOn == null ? null : LocalDate.parse(openedOn))
            .param("closedOn", closedOn == null ? null : LocalDate.parse(closedOn))
            .update();
    }

    private void reload() {
        jdbcClient.sql("CALL reload_localdata()").update();
    }

    private long placeId(String lotAddress) {
        return jdbcClient.sql("SELECT id FROM place WHERE lot_address = :lot")
            .param("lot", lotAddress)
            .query(Long.class)
            .single();
    }

    private boolean placeExists(String lotAddress) {
        return jdbcClient.sql("SELECT EXISTS (SELECT 1 FROM place WHERE lot_address = :lot)")
            .param("lot", lotAddress)
            .query(Boolean.class)
            .single();
    }

    private String roadAddress(String lotAddress) {
        return jdbcClient.sql("SELECT road_address FROM place WHERE lot_address = :lot")
            .param("lot", lotAddress)
            .query(String.class)
            .single();
    }

    private long storeId(String managementNo) {
        return jdbcClient.sql("SELECT id FROM store WHERE management_no = :no")
            .param("no", managementNo)
            .query(Long.class)
            .single();
    }

    private LocalDate closedOn(String managementNo) {
        return jdbcClient.sql("SELECT closed_on FROM store WHERE management_no = :no")
            .param("no", managementNo)
            .query((rs, rowNum) -> rs.getObject("closed_on", LocalDate.class))
            .single();
    }

    private List<String> managementNosAt(long placeId) {
        return jdbcClient.sql("SELECT management_no FROM store WHERE place_id = :placeId ORDER BY opened_on, id")
            .param("placeId", placeId)
            .query(String.class)
            .list();
    }

    private long count(String sql) {
        return jdbcClient.sql(sql).query(Long.class).single();
    }
}
