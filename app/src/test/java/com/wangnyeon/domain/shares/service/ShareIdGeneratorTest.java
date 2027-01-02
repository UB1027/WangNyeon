package com.wangnyeon.domain.shares.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ShareIdGeneratorTest {

    private final ShareIdGenerator generator = new ShareIdGenerator();

    @Test
    void URL에_그대로_쓸_수_있는_영문_숫자_10자리를_만든다() {
        assertThat(generator.generate()).matches("[0-9A-Za-z]{" + ShareIdGenerator.LENGTH + "}");
    }

    @Test
    void 만들_때마다_다른_id를_만든다() {
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            ids.add(generator.generate());
        }

        assertThat(ids).hasSize(1000);
    }
}
