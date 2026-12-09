package com.rboner.finance.reconciliation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;

import com.rboner.finance.account.AccountDtos.AccountResponse;
import com.rboner.finance.support.IntegrationTest;
import com.rboner.finance.support.MutableClock;
import java.sql.Connection;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class ReconciliationIntegrationTest extends IntegrationTest {

    @Autowired
    ReconciliationService reconciliation;

    @MockitoSpyBean
    MutableClock reconciliationClock;

    @Test
    void ledgerAndBalancesAgreeAfterNormalActivity() {
        data.fundedAccount(data.customer(), "75.00");

        ReconciliationReport report = reconciliation.run();

        assertThat(report.consistent()).isTrue();
        assertThat(report.currencyPositions()).allSatisfy(position -> assertThat(
                position.customerBalances().add(position.cashAccountBalance())).isZero());
    }

    @Test
    void theNightlyCheckReadsInOneReadOnlyRepeatableReadTransaction() {
        Thread caller = Thread.currentThread();
        AtomicReference<Boolean> readOnly = new AtomicReference<>();
        AtomicReference<Integer> isolation = new AtomicReference<>();
        doAnswer(invocation -> {
            if (Thread.currentThread() == caller) {
                readOnly.set(TransactionSynchronizationManager.isCurrentTransactionReadOnly());
                isolation.set(TransactionSynchronizationManager.getCurrentTransactionIsolationLevel());
            }
            return invocation.callRealMethod();
        }).when(reconciliationClock).instant();

        reconciliation.nightlyCheck();

        assertThat(readOnly).hasValue(true);
        assertThat(isolation).hasValue(Connection.TRANSACTION_REPEATABLE_READ);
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
