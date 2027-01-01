package com.wangnyeon.domain.years.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class YearPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withUserConfiguration(Config.class);

    @EnableConfigurationProperties(YearProperties.class)
    static class Config {
    }

    @Test
    void 최소_연도를_바인딩한다() {
        runner.withPropertyValues("wangnyeon.years.min=1990")
            .run(ctx -> assertThat(ctx.getBean(YearProperties.class).min()).isEqualTo(1990));
    }

    @Test
    void 최소_연도가_1900_미만이면_기동에_실패한다() {
        runner.withPropertyValues("wangnyeon.years.min=1899")
            .run(ctx -> assertThat(ctx).hasFailed());
    }

    @Test
    void 최소_연도_설정이_없으면_기동에_실패한다() {
        runner.run(ctx -> assertThat(ctx).hasFailed());
    }
}
