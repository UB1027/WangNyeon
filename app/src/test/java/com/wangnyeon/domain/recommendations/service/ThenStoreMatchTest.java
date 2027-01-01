package com.wangnyeon.domain.recommendations.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.wangnyeon.domain.recommendations.dto.MatchStatus;
import com.wangnyeon.domain.recommendations.repository.StoreRow;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ThenStoreMatchTest {

    private static final long PLACE_ID = 1L;

    @Test
    void 그해에_다른_가게가_있었으면_DIFFERENT_STORE다() {
        StoreRow old = store(1, "충장다방", "충장다방", "1995-03-01", "2012-06-30");
        StoreRow current = store(2, "Cafe 충장", "cafe충장", "2012-09-01", null);

        ThenStoreMatch match = ThenStoreMatch.of(current, List.of(old, current), 2010);

        assertThat(match.status()).isEqualTo(MatchStatus.DIFFERENT_STORE);
        assertThat(match.thenStores()).containsExactly(old);
    }

    @Test
    void 그해에도_지금_가게가_있었으면_SAME_STORE다() {
        StoreRow current = store(1, "금남식당", "금남식당", "1990-01-01", null);

        ThenStoreMatch match = ThenStoreMatch.of(current, List.of(current), 2000);

        assertThat(match.status()).isEqualTo(MatchStatus.SAME_STORE);
        assertThat(match.thenStores()).containsExactly(current);
    }

    @Test
    void 같은_자리에_같은_이름으로_다시_신고한_가게는_SAME_STORE다() {
        StoreRow before = store(1, "금남식당", "금남식당", "1990-01-01", "2015-01-01");
        StoreRow current = store(2, "금남 식당", "금남식당", "2015-02-01", null);

        ThenStoreMatch match = ThenStoreMatch.of(current, List.of(before, current), 2010);

        assertThat(match.status()).isEqualTo(MatchStatus.SAME_STORE);
        assertThat(match.thenStores()).containsExactly(before);
    }

    @Test
    void 그해에_그_자리_기록이_없으면_NO_RECORD다() {
        StoreRow current = store(1, "용봉분식", "용봉분식", "2020-01-01", null);

        ThenStoreMatch match = ThenStoreMatch.of(current, List.of(current), 2010);

        assertThat(match.status()).isEqualTo(MatchStatus.NO_RECORD);
        assertThat(match.thenStores()).isEmpty();
    }

    @Test
    void 그해_가게가_여럿이면_그해_영업한_날이_긴_순서로_놓는다() {
        StoreRow closedInMarch = store(1, "상무횟집", "상무횟집", "2005-01-01", "2011-03-31");
        StoreRow wholeYear = store(2, "상무치킨", "상무치킨", "2008-05-01", "2019-12-31");
        StoreRow openedInJune = store(3, "상무 국밥", "상무국밥", "2011-06-01", null);

        ThenStoreMatch match = ThenStoreMatch.of(openedInJune, List.of(closedInMarch, wholeYear, openedInJune), 2011);

        assertThat(match.status()).isEqualTo(MatchStatus.SAME_STORE);
        assertThat(match.thenStores()).containsExactly(wholeYear, openedInJune, closedInMarch);
    }

    @Test
    void 그해_1월_1일에_폐업한_가게도_그해_가게로_센다() {
        StoreRow old = store(1, "옛가게", "옛가게", "2000-01-01", "2010-01-01");
        StoreRow current = store(2, "새가게", "새가게", "2012-01-01", null);

        assertThat(ThenStoreMatch.of(current, List.of(old, current), 2010).thenStores()).containsExactly(old);
    }

    @Test
    void 그해_12월_31일에_개업한_가게도_그해_가게로_센다() {
        StoreRow current = store(1, "새가게", "새가게", "2010-12-31", null);

        assertThat(ThenStoreMatch.of(current, List.of(current), 2010).status()).isEqualTo(MatchStatus.SAME_STORE);
    }

    @Test
    void 전해_12월_31일에_폐업한_가게는_그해_가게가_아니다() {
        StoreRow old = store(1, "옛가게", "옛가게", "2000-01-01", "2009-12-31");
        StoreRow current = store(2, "새가게", "새가게", "2012-01-01", null);

        assertThat(ThenStoreMatch.of(current, List.of(old, current), 2010).status()).isEqualTo(MatchStatus.NO_RECORD);
    }

    private static StoreRow store(long id, String name, String nameKey, String openedOn, String closedOn) {
        return new StoreRow(id, PLACE_ID, name, nameKey, "광주 동구 충장로 1",
            LocalDate.parse(openedOn), closedOn == null ? null : LocalDate.parse(closedOn));
    }
}
