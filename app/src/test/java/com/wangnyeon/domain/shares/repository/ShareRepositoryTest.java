package com.wangnyeon.domain.shares.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.wangnyeon.domain.recommendations.dto.MatchStatus;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

// 실제 PostgreSQL 스키마(JSONB, 측정 주가 NULL이면 묶지 않는 UNIQUE)로 검증하고 롤백한다. 실제 데이터와 겹치지 않는 id·추천 id를 쓴다.
@SpringBootTest
@Transactional
class ShareRepositoryTest {

    private static final LocalDate MEASURED_WEEK = LocalDate.of(2026, 12, 28);

    @Autowired
    private ShareRepository shareRepository;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void 저장한_스냅샷을_id로_그대로_읽는다() {
        ShareSnapshot snapshot = snapshot("wn-test-cafe", 2010, MEASURED_WEEK);

        assertThat(shareRepository.insertIfAbsent("wnTest0001", snapshot)).isTrue();

        assertThat(shareRepository.findSnapshotById("wnTest0001")).hasValue(snapshot);
    }

    @Test
    void 추천_연도_측정_주로_id를_찾는다() {
        shareRepository.insertIfAbsent("wnTest0001", snapshot("wn-test-cafe", 2010, MEASURED_WEEK));

        assertThat(shareRepository.findIdByKey("wn-test-cafe", 2010, MEASURED_WEEK)).hasValue("wnTest0001");
        assertThat(shareRepository.findIdByKey("wn-test-cafe", 2011, MEASURED_WEEK)).isEmpty();
        assertThat(shareRepository.findIdByKey("wn-test-cafe", 2010, MEASURED_WEEK.plusWeeks(1))).isEmpty();
    }

    @Test
    void 같은_추천_연도_측정_주는_다시_저장하지_않는다() {
        shareRepository.insertIfAbsent("wnTest0001", snapshot("wn-test-cafe", 2010, MEASURED_WEEK));

        assertThat(shareRepository.insertIfAbsent("wnTest0002", snapshot("wn-test-cafe", 2010, MEASURED_WEEK))).isFalse();
        assertThat(shareRepository.findSnapshotById("wnTest0002")).isEmpty();
    }

    @Test
    void 측정_주를_모르는_링크는_같은_추천_연도라도_따로_저장한다() {
        assertThat(shareRepository.insertIfAbsent("wnTest0001", snapshot("wn-test-cafe", 2010, null))).isTrue();
        assertThat(shareRepository.insertIfAbsent("wnTest0002", snapshot("wn-test-cafe", 2010, null))).isTrue();

        assertThat(shareRepository.findSnapshotById("wnTest0001")).isPresent();
        assertThat(shareRepository.findSnapshotById("wnTest0002")).isPresent();
    }

    @Test
    void id가_겹치면_저장하지_않는다() {
        shareRepository.insertIfAbsent("wnTest0001", snapshot("wn-test-cafe", 2010, MEASURED_WEEK));

        assertThat(shareRepository.insertIfAbsent("wnTest0001", snapshot("wn-test-other", 1999, MEASURED_WEEK))).isFalse();
        assertThat(shareRepository.findSnapshotById("wnTest0001"))
            .get()
            .extracting(ShareSnapshot::recommendationId)
            .isEqualTo("wn-test-cafe");
    }

    @Test
    void 현재_가게가_없는_스냅샷도_null로_읽는다() {
        ShareSnapshot snapshot = new ShareSnapshot(
            "wn-test-none", "왕년테스트식당", 1, 4.0, List.of("GPT"), 2010, MEASURED_WEEK, 3,
            MatchStatus.NO_RECORD, null, null, List.of(), "AI 추천 맛집 '왕년테스트식당', 2010년에는 그 자리에 음식점 기록이 없어.");
        shareRepository.insertIfAbsent("wnTest0001", snapshot);

        assertThat(shareRepository.findSnapshotById("wnTest0001")).hasValue(snapshot);
    }

    @Test
    void 없는_id는_빈_값을_돌려준다() {
        assertThat(shareRepository.findSnapshotById("wnMissing0")).isEmpty();
    }

    // 이미 공유된 링크의 snapshot 형식이다. 이 JSON을 고쳐야 테스트가 통과한다면 예전 링크가 열리지 않는다는 뜻이다.
    @Test
    void 이미_저장된_형식의_스냅샷을_읽는다() {
        jdbcClient.sql("""
                INSERT INTO share (id, recommendation_id, year, measured_week, snapshot)
                VALUES ('wnGolden01', 'wn-test-golden', 2010, DATE '2026-12-28', CAST(:snapshot AS JSONB))
                """)
            .param("snapshot", """
                {
                  "recommendationId": "wn-test-golden",
                  "name": "왕년테스트카페",
                  "mentionCount": 3,
                  "averageRank": 1.3,
                  "mentionedBy": ["GPT", "Claude", "Gemini"],
                  "year": 2010,
                  "measuredWeek": "2026-12-28",
                  "modelCount": 3,
                  "status": "DIFFERENT_STORE",
                  "placeId": 10,
                  "currentStore": {"name": "Cafe 왕년테스트", "address": "왕년테스트시 가로 1", "openedOn": "2012-09-01", "closedOn": null},
                  "thenStores": [
                    {"name": "왕년테스트다방", "address": "왕년테스트시 가로 1", "openedOn": "1995-03-01", "closedOn": "2012-06-30"}
                  ],
                  "message": "AI 추천 맛집 '왕년테스트카페', 2010년에 '왕년테스트다방' 있던 자리야. (왕년테스트시 가로 1)"
                }
                """)
            .update();

        assertThat(shareRepository.findSnapshotById("wnGolden01"))
            .hasValue(snapshot("wn-test-golden", 2010, MEASURED_WEEK));
    }

    private static ShareSnapshot snapshot(String recommendationId, int year, LocalDate measuredWeek) {
        return new ShareSnapshot(
            recommendationId, "왕년테스트카페", 3, 1.3, List.of("GPT", "Claude", "Gemini"), year, measuredWeek, 3,
            MatchStatus.DIFFERENT_STORE, 10L,
            new ShareSnapshot.Store("Cafe 왕년테스트", "왕년테스트시 가로 1", LocalDate.of(2012, 9, 1), null),
            List.of(new ShareSnapshot.Store("왕년테스트다방", "왕년테스트시 가로 1", LocalDate.of(1995, 3, 1), LocalDate.of(2012, 6, 30))),
            "AI 추천 맛집 '왕년테스트카페', %d년에 '왕년테스트다방' 있던 자리야. (왕년테스트시 가로 1)".formatted(year));
    }
}
