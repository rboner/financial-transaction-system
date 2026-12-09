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
        assertThat(registry.get(MovementMetrics.POSTING_TIME).tag("type", "DEPOSIT").timer().count()).isPositive();
    }

    private double count(String type, String status, String reason) {
        var counter = registry.find(MovementMetrics.COUNT)
                .tags("type", type, "status", status, "reason", reason)
                .counter();
        return counter == null ? 0 : counter.count();
    }
}
