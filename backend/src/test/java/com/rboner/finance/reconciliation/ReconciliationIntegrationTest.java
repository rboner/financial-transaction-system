package com.rboner.finance.reconciliation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doAnswer;

import com.rboner.finance.account.AccountDtos.AccountResponse;
import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.common.money.CurrencyCode;
import com.rboner.finance.support.IntegrationTest;
import com.rboner.finance.support.MutableClock;
import com.rboner.finance.support.TestData;
import com.rboner.finance.support.TestData.CustomerWithLogin;
import com.rboner.finance.transaction.MoneyMovementService;
import com.rboner.finance.transaction.TransactionDtos.TransferRequest;
import com.rboner.finance.transaction.TransactionDtos.WithdrawalRequest;
import com.rboner.finance.transaction.TransactionStatus;
import java.math.BigDecimal;
import java.sql.Connection;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class ReconciliationIntegrationTest extends IntegrationTest {

    @Autowired
    ReconciliationService reconciliation;

    @Autowired
    MoneyMovementService money;

    @Autowired
    TransactionTemplate transactionTemplate;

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

    @Test
    void aSuccessfulTransactionWithExtraEntriesIsReported() {
        CustomerWithLogin sender = data.customer();
        AccountResponse from = data.fundedAccount(sender, "75.00");
        AccountResponse to = data.account(data.customer(), CurrencyCode.TRY);
        UUID transfer = money.transfer(sender.user(), TestData.key(),
                new TransferRequest(from.id(), to.accountNumber(), BigDecimal.TEN, null)).transaction().id();

        ReconciliationReport report = runWithABalancedPairOfEntriesAddedTo(transfer);

        assertThat(report.consistent()).isFalse();
        assertThat(report.unbalancedTransactions()).singleElement().satisfies(unbalanced -> {
            assertThat(unbalanced.transactionId()).isEqualTo(transfer);
            assertThat(unbalanced.entryCount()).isEqualTo(4);
            assertThat(unbalanced.entrySum()).isEqualByComparingTo("0");
        });
        assertThat(report.balanceMismatches()).isEmpty();
        assertThat(report.unexpectedPostings()).isEmpty();
    }

    @Test
    void entriesOnAFailedTransactionAreReported() {
        CustomerWithLogin owner = data.customer();
        AccountResponse empty = data.account(owner, CurrencyCode.TRY);
        assertThatThrownBy(() -> money.withdraw(owner.user(), TestData.key(),
                new WithdrawalRequest(empty.id(), BigDecimal.TEN, null)))
                .isInstanceOf(ApiException.class);
        UUID failed = jdbc.sql("select id from transactions where source_account_id = ? and status = 'FAILED'")
                .param(empty.id()).query(UUID.class).single();

        ReconciliationReport report = runWithABalancedPairOfEntriesAddedTo(failed);

        assertThat(report.consistent()).isFalse();
        assertThat(report.unexpectedPostings()).singleElement().satisfies(unexpected -> {
            assertThat(unexpected.transactionId()).isEqualTo(failed);
            assertThat(unexpected.status()).isEqualTo(TransactionStatus.FAILED);
        });
        assertThat(report.balanceMismatches()).isEmpty();
        assertThat(report.unbalancedTransactions()).isEmpty();
    }

    /**
     * Moves 1.00 from the cash account to a fresh customer account under an existing transaction and updates the
     * stored balance to match, so only the per-transaction checks can notice. Everything is rolled back.
     */
    private ReconciliationReport runWithABalancedPairOfEntriesAddedTo(UUID transactionId) {
        AccountResponse credited = data.account(data.customer(), CurrencyCode.TRY);
        Long cash = jdbc.sql("select id from accounts where type = 'SYSTEM' and currency = 'TRY'")
                .query(Long.class).single();
        return transactionTemplate.execute(status -> {
            status.setRollbackOnly();
            addEntry(transactionId, credited.id(), "CREDIT", "1.00");
            addEntry(transactionId, cash, "DEBIT", "-1.00");
            jdbc.sql("update accounts set balance = balance + 1 where id = ?").param(credited.id()).update();
            return reconciliation.run();
        });
    }

    private void addEntry(UUID transactionId, Long accountId, String direction, String amount) {
        jdbc.sql("""
                        insert into ledger_entries (transaction_id, account_id, direction, amount, created_at)
                        values (?, ?, ?, ?, now())
                        """)
                .params(transactionId, accountId, direction, new BigDecimal(amount)).update();
    }
}
