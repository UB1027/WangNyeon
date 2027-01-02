package com.wangnyeon.global;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

// 관리 포트(8081)와 별개로 앱 포트에서도 프로브를 열어 두는지 확인한다.
@SpringBootTest
@AutoConfigureMockMvc
class ProbePathsTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void 앱_포트에서_livez와_readyz를_연다() {
        assertThat(mvc.get().uri("/livez")).hasStatusOk();
        assertThat(mvc.get().uri("/readyz")).hasStatusOk();
    }
}
