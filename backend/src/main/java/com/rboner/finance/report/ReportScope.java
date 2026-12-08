package com.rboner.finance.report;

import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Whether a report covers the whole institution or one account. Money "in" and "out" mean different things in
 * each: for the institution it is money crossing its boundary (deposits and withdrawals), for an account it is
 * money arriving at or leaving that account. The SQL fragments are constants, never built from user input.
 */
sealed interface ReportScope {

    String filter();

    String inflow();

    String outflow();

    JdbcClient.StatementSpec bind(JdbcClient.StatementSpec statement);

    record Institution() implements ReportScope {

        @Override
        public String filter() {
            return "true";
        }

        @Override
        public String inflow() {
            return "t.type = 'DEPOSIT'";
        }

        @Override
        public String outflow() {
            return "t.type = 'WITHDRAWAL'";
        }

        @Override
        public JdbcClient.StatementSpec bind(JdbcClient.StatementSpec statement) {
            return statement;
        }
    }

    record SingleAccount(long accountId) implements ReportScope {

        @Override
        public String filter() {
            return "(t.source_account_id = :accountId or t.target_account_id = :accountId)";
        }

        @Override
        public String inflow() {
            return "t.target_account_id = :accountId";
        }

        @Override
        public String outflow() {
            return "t.source_account_id = :accountId";
        }

        @Override
        public JdbcClient.StatementSpec bind(JdbcClient.StatementSpec statement) {
            return statement.param("accountId", accountId);
        }
    }
}
