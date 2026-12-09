package com.rboner.finance.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class AppPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(Config.class)
            .withPropertyValues(
                    "app.security.jwt-secret=test-secret-0123456789-0123456789",
                    "app.security.token-ttl=PT8H",
                    "app.security.bootstrap-admin.username=admin",
                    "app.security.bootstrap-admin.password=admin12345",
                    "app.security.cors-allowed-origins=http://localhost:5173",
                    "app.transactions.max-amount=1000000.00",
                    "app.transactions.lock-timeout=3s",
                    "app.transactions.pending-timeout=PT2M",
                    "app.transactions.pending-sweep-interval=PT30S",
                    "app.reporting.time-zone=Europe/Istanbul");

    @Test
    void completeSettingsBind() {
        runner.run(context -> assertThat(context).hasNotFailed().hasSingleBean(AppProperties.class));
    }

    @Test
    void anEmptyTransactionLimitStopsStartup() {
        runner.withPropertyValues("app.transactions.max-amount=")
                .run(context -> assertThat(context).getFailure()
                        .rootCause().hasMessageContaining("transactions.maxAmount"));
    }

    @Test
    void bootstrapAdminCredentialsAreNotCheckedWhenBinding() {
        runner.withPropertyValues("app.security.bootstrap-admin.username=", "app.security.bootstrap-admin.password=")
                .run(context -> assertThat(context).hasNotFailed());
        runner.withPropertyValues("app.security.bootstrap-admin.password=" + "ş".repeat(37))
                .run(context -> assertThat(context).hasNotFailed());
    }

    @EnableConfigurationProperties(AppProperties.class)
    static class Config {
    }
}
