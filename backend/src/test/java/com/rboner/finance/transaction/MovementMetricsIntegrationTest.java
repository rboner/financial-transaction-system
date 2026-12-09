package com.rboner.finance.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rboner.finance.account.AccountDtos.AccountResponse;
import com.rboner.finance.common.money.CurrencyCode;
import com.rboner.finance.support.IntegrationTest;
import com.rboner.finance.support.TestData;
import com.rboner.finance.support.TestData.CustomerWithLogin;
import com.rboner.finance.transaction.TransactionDtos.DepositRequest;
import com.rboner.finance.transaction.TransactionDtos.WithdrawalRequest;
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import org.springframework.dao.DataAccessException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class MovementMetricsIntegrationTest extends IntegrationTest {

    @Autowired
    MoneyMovementService money;

    @Autowired
    MeterRegistry registry;

    @Test
    void finishedMovementsAreCountedByTypeStatusAndReason() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);
        double depositsBefore = count("DEPOSIT", "SUCCESS", "none");
        double rejectionsBefore = count("WITHDRAWAL", "FAILED", "INSUFFICIENT_FUNDS");

        money.deposit(owner.user(), TestData.key(), new DepositRequest(account.id(), new BigDecimal("5.00"), null));
        assertThatThrownBy(() -> money.withdraw(owner.user(), TestData.key(),
                new WithdrawalRequest(account.id(), new BigDecimal("50.00"), null)))
                .isInstanceOf(MovementFailedException.class);

        assertThat(count("DEPOSIT", "SUCCESS", "none")).isEqualTo(depositsBefore + 1);
        assertThat(count("WITHDRAWAL", "FAILED", "INSUFFICIENT_FUNDS")).isEqualTo(rejectionsBefore + 1);
        var postingTime = registry.get(MovementMetrics.POSTING_TIME).tag("type", "DEPOSIT").timer();
        assertThat(postingTime.count()).isPositive();
        assertThat(postingTime.takeSnapshot().histogramCounts()).isNotEmpty();
    }

    @Test
    void anUnexpectedPostingErrorIsCountedAsAnInternalError() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);
        double before = count("DEPOSIT", "FAILED", "INTERNAL_ERROR");
        jdbc.sql("""
                create function fail_metrics_ledger_insert() returns trigger language plpgsql as $$
                begin
                    raise exception 'posting failed';
                end;
                $$
                """).update();
        jdbc.sql("""
                create trigger trg_fail_metrics_ledger_insert before insert on ledger_entries
                for each row when (new.account_id = %d) execute function fail_metrics_ledger_insert()
                """.formatted(account.id())).update();
        try {
            assertThatThrownBy(() -> money.deposit(owner.user(), TestData.key(),
                    new DepositRequest(account.id(), BigDecimal.TEN, null)))
                    .isInstanceOf(DataAccessException.class);
        } finally {
            jdbc.sql("drop trigger trg_fail_metrics_ledger_insert on ledger_entries").update();
            jdbc.sql("drop function fail_metrics_ledger_insert()").update();
        }

        assertThat(count("DEPOSIT", "FAILED", "INTERNAL_ERROR")).isEqualTo(before + 1);
    }

    private double count(String type, String status, String reason) {
        var counter = registry.find(MovementMetrics.COUNT)
                .tags("type", type, "status", status, "reason", reason)
                .counter();
        return counter == null ? 0 : counter.count();
    }
}
