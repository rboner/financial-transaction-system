package com.rboner.finance.report;

import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Whether a report covers the whole institution or one account. Money "in" and "out" mean different things in
 * each: for the institution it is money crossing its boundary (deposits and withdrawals), for an account it is
 * money arriving at or leaving that account. The SQL fragments are constants, never built from user input.
 */
record ReportScope(Long accountId) {

    static ReportScope system() {
        return new ReportScope(null);
    }

    static ReportScope account(Long accountId) {
        return new ReportScope(accountId);
    }

    boolean isAccount() {
        return accountId != null;
    }

    String filter() {
        return isAccount() ? "(t.source_account_id = :accountId or t.target_account_id = :accountId)" : "true";
    }

    String inflow() {
        return isAccount() ? "t.target_account_id = :accountId" : "t.type = 'DEPOSIT'";
    }

    String outflow() {
        return isAccount() ? "t.source_account_id = :accountId" : "t.type = 'WITHDRAWAL'";
    }

    JdbcClient.StatementSpec bind(JdbcClient.StatementSpec statement) {
        return isAccount() ? statement.param("accountId", accountId) : statement;
    }
}
