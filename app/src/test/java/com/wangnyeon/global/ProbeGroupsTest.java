package com.wangnyeon.global;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

// readiness 그룹에는 db가 있고 liveness 그룹에는 없어야 한다.
// liveness에 db가 들어가면 DB 장애 때 재시작만 반복되므로 이 테스트가 잡는다.
// 어떤 항목을 보는지 응답에 드러나도록 이 테스트에서만 그룹의 components를 보여 준다.
@SpringBootTest(properties = {
    "management.endpoint.health.group.liveness.show-components=always",
    "management.endpoint.health.group.readiness.show-components=always"
})
@AutoConfigureMockMvc
class ProbeGroupsTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void readiness는_DB_상태를_본다() {
        assertThat(mvc.get().uri("/readyz"))
            .hasStatusOk()
            .bodyJson()
            .hasPath("$.components.readinessState")
            .hasPath("$.components.db");
    }

    @Test
    void liveness는_DB_상태를_보지_않는다() {
        // livenessState가 보여야 components가 실제로 응답에 나온 것이다. 없으면 아래 검사는 늘 통과한다.
        assertThat(mvc.get().uri("/livez"))
            .hasStatusOk()
            .bodyJson()
            .hasPath("$.components.livenessState")
            .doesNotHavePath("$.components.db");
    }
}
