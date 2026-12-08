package com.rboner.finance.reconciliation;

import static org.assertj.core.api.Assertions.assertThat;

import com.rboner.finance.account.AccountDtos.AccountResponse;
import com.rboner.finance.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ReconciliationIntegrationTest extends IntegrationTest {

    @Autowired
    ReconciliationService reconciliation;

    @Test
    void ledgerAndBalancesAgreeAfterNormalActivity() {
        data.fundedAccount(data.customer(), "75.00");

        ReconciliationReport report = reconciliation.run();

        assertThat(report.consistent()).isTrue();
        assertThat(report.currencyPositions()).allSatisfy(position -> assertThat(
                position.customerBalances().add(position.cashAccountBalance())).isZero());
    }

    @Test
    void aBalanceChangedOutsideTheLedgerIsReported() {
        AccountResponse account = data.fundedAccount(data.customer(), "75.00");
        jdbc.sql("update accounts set balance = balance + 1 where id = ?").param(account.id()).update();
        try {
            ReconciliationReport report = reconciliation.run();

            assertThat(report.consistent()).isFalse();
            assertThat(report.balanceMismatches()).singleElement().satisfies(mismatch -> {
                assertThat(mismatch.accountId()).isEqualTo(account.id());
                assertThat(mismatch.storedBalance()).isEqualByComparingTo("76.00");
                assertThat(mismatch.ledgerBalance()).isEqualByComparingTo("75.00");
            });
        } finally {
            jdbc.sql("update accounts set balance = balance - 1 where id = ?").param(account.id()).update();
        }
    }
}
