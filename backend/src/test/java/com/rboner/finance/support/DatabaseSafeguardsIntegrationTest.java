package com.rboner.finance.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.support.TransactionTemplate;

class DatabaseSafeguardsIntegrationTest extends IntegrationTest {

    @Autowired
    TransactionTemplate transactionTemplate;

    @Test
    void everyPooledConnectionCarriesAStatementTimeout() {
        assertThat(jdbc.sql("show statement_timeout").query(String.class).single()).isEqualTo("30s");
    }

    @Test
    void everyPooledConnectionEndsTransactionsLeftIdle() {
        assertThat(jdbc.sql("show idle_in_transaction_session_timeout").query(String.class).single()).isEqualTo("10s");
    }

    @Test
    void aStatementRunningPastTheTimeoutIsCancelled() {
        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> {
            jdbc.sql("set local statement_timeout = '200ms'").update();
            jdbc.sql("select pg_sleep(2)").query().singleValue();
        })).isInstanceOf(DataAccessException.class).hasMessageContaining("statement timeout");
    }
}
