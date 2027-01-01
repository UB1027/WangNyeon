package com.wangnyeon.domain.recommendations.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.wangnyeon.domain.recommendations.dto.MatchStatus;
import com.wangnyeon.domain.recommendations.repository.StoreRow;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ShareMessageTest {

    private static final AiPick PICK = new AiPick("e1", "카페 충장", 3, 1.5, List.of("ChatGPT"));
    private static final StoreRow CURRENT = store(1, "Cafe 충장");

    @Test
    void 같은_가게면_그해에도_있던_가게라고_쓴다() {
        ThenStoreMatch match = new ThenStoreMatch(MatchStatus.SAME_STORE, List.of(CURRENT));

        assertThat(ShareMessage.of(PICK, CURRENT, match, 2010))
            .isEqualTo("AI 추천 맛집 '카페 충장', 2010년에도 같은 자리에 있던 그 가게야. (광주 동구 충장로 1)");
    }

    @Test
    void 다른_가게가_하나면_그_가게_자리라고_쓴다() {
        ThenStoreMatch match = new ThenStoreMatch(MatchStatus.DIFFERENT_STORE, List.of(store(2, "충장다방")));

        assertThat(ShareMessage.of(PICK, CURRENT, match, 2010))
            .isEqualTo("AI 추천 맛집 '카페 충장', 2010년에 '충장다방' 있던 자리야. (광주 동구 충장로 1)");
    }

    @Test
    void 다른_가게가_둘이면_둘_다_이름을_쓰고_건물이라고_쓴다() {
        ThenStoreMatch match = new ThenStoreMatch(MatchStatus.DIFFERENT_STORE,
            List.of(store(2, "상무치킨"), store(3, "상무횟집")));

        assertThat(ShareMessage.of(PICK, CURRENT, match, 2011))
            .isEqualTo("AI 추천 맛집 '카페 충장', 2011년에 '상무치킨', '상무횟집' 있던 건물이야. (광주 동구 충장로 1)");
    }

    @Test
    void 다른_가게가_셋_이상이면_두_곳만_이름을_쓰고_나머지는_곳_수로_쓴다() {
        ThenStoreMatch match = new ThenStoreMatch(MatchStatus.DIFFERENT_STORE,
            List.of(store(2, "가"), store(3, "나"), store(4, "다"), store(5, "라")));

        assertThat(ShareMessage.of(PICK, CURRENT, match, 2011))
            .isEqualTo("AI 추천 맛집 '카페 충장', 2011년에 '가', '나' 외 2곳 있던 건물이야. (광주 동구 충장로 1)");
    }

    @Test
    void 기록이_없으면_음식점_기록이_없다고_쓴다() {
        ThenStoreMatch match = new ThenStoreMatch(MatchStatus.NO_RECORD, List.of());

        assertThat(ShareMessage.of(PICK, CURRENT, match, 2010))
            .isEqualTo("AI 추천 맛집 '카페 충장', 2010년에는 그 자리에 음식점 기록이 없어. (광주 동구 충장로 1)");
    }

    @Test
    void 위치를_정하지_못한_추천은_문장을_만들지_않는다() {
        ThenStoreMatch match = new ThenStoreMatch(MatchStatus.AMBIGUOUS, List.of());

        assertThatThrownBy(() -> ShareMessage.of(PICK, CURRENT, match, 2010))
            .isInstanceOf(IllegalArgumentException.class);
    }

    private static StoreRow store(long id, String name) {
        return new StoreRow(id, 1L, name, name, "광주 동구 충장로 1", LocalDate.of(2000, 1, 1), null);
    }
}
