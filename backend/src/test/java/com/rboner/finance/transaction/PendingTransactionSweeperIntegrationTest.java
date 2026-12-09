package com.rboner.finance.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rboner.finance.account.Account;
import com.rboner.finance.account.AccountDtos.AccountResponse;
import com.rboner.finance.account.AccountRepository;
import com.rboner.finance.account.AccountType;
import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.common.money.CurrencyCode;
import com.rboner.finance.config.AppProperties;
import com.rboner.finance.support.IntegrationTest;
import com.rboner.finance.support.TestData;
import com.rboner.finance.support.TestData.CustomerWithLogin;
import com.rboner.finance.transaction.TransactionDtos.DepositRequest;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The clock is pinned in the past, so the scheduled sweeper, which shares it, applies the same cutoff as these tests
 * and leaves the rows of other tests alone.
 */
class PendingTransactionSweeperIntegrationTest extends IntegrationTest {

    private static final Instant NOW = Instant.parse("2018-02-01T10:00:00Z");
    private static final BigDecimal AMOUNT = new BigDecimal("10.00");

    @Autowired
    PendingTransactionSweeper sweeper;

    @Autowired
    TransactionRepository transactions;

    @Autowired
    AccountRepository accounts;

    @Autowired
    MoneyMovementService money;

    @Autowired
    AppProperties properties;

    @Autowired
    TransactionTemplate transactionTemplate;

    @Autowired
    MeterRegistry registry;

    private CustomerWithLogin owner;
    private AccountResponse account;
    private Instant cutoff;

    @BeforeEach
    void pinTheClock() {
        owner = data.customer();
        account = data.account(owner, CurrencyCode.TRY);
        clock.set(NOW.toString());
        cutoff = NOW.minus(properties.transactions().pendingTimeout());
    }

    @Test
    void onlyTransactionsPendingSinceBeforeTheCutoffAreFailed() {
        String staleKey = TestData.key();
        String atCutoffKey = TestData.key();
        UUID stale = pendingDeposit(staleKey, cutoff.minusSeconds(1));
        UUID atCutoff = pendingDeposit(atCutoffKey, cutoff);

        sweeper.failStalePendingTransactions();

        assertFailedWithProcessingTimeout(stale);
        assertThat(statusOf(atCutoff)).isEqualTo(TransactionStatus.PENDING);
        assertThatThrownBy(() -> money.deposit(owner.user(), atCutoffKey, sameDeposit()))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.code()).isEqualTo(ErrorCode.TRANSACTION_IN_PROGRESS));
        assertThatThrownBy(() -> money.deposit(owner.user(), staleKey, sameDeposit()))
                .isInstanceOfSatisfying(MovementFailedException.class, ex -> {
                    assertThat(ex.code()).isEqualTo(ErrorCode.PROCESSING_TIMEOUT);
                    assertThat(ex.replayed()).isTrue();
                    assertThat(ex.transaction().id()).isEqualTo(stale);
                });
    }

    @Test
    void aTransactionLockedByARunningPosterIsSkippedUntilReleased() throws Exception {
        UUID held = pendingDeposit(TestData.key(), cutoff.minusSeconds(60));
        UUID free = pendingDeposit(TestData.key(), cutoff.minusSeconds(60));
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            Future<?> poster = pool.submit(() -> transactionTemplate.executeWithoutResult(status -> {
                transactions.findByIdForUpdate(held).orElseThrow();
                locked.countDown();
                awaitQuietly(release);
            }));
            try {
                assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();
                sweeper.failStalePendingTransactions();

                assertFailedWithProcessingTimeout(free);
                assertThat(statusOf(held)).isEqualTo(TransactionStatus.PENDING);
            } finally {
                release.countDown();
            }
            poster.get(10, TimeUnit.SECONDS);
        }

        sweeper.failStalePendingTransactions();
        assertFailedWithProcessingTimeout(held);
    }

    @Test
    void eachTimedOutTransactionIsCountedOnceInTheMetrics() {
        double before = timedOutWithdrawals();
        UUID stale = pending(TestData.key(), cutoff.minusSeconds(1),
                (customer, cash) -> MovementCommand.withdrawal(customer, cash, AMOUNT, null));

        sweeper.failStalePendingTransactions();
        assertFailedWithProcessingTimeout(stale);
        sweeper.failStalePendingTransactions();

        assertThat(timedOutWithdrawals()).isEqualTo(before + 1);
    }

    private double timedOutWithdrawals() {
        Counter counter = registry.find(MovementMetrics.COUNT)
                .tags("type", "WITHDRAWAL", "status", "FAILED", "reason", "PROCESSING_TIMEOUT")
                .counter();
        return counter == null ? 0 : counter.count();
    }

    private UUID pendingDeposit(String idempotencyKey, Instant createdAt) {
        return pending(idempotencyKey, createdAt,
                (customer, cash) -> MovementCommand.deposit(cash, customer, AMOUNT, null));
    }

    private UUID pending(String idempotencyKey, Instant createdAt,
                         BiFunction<Account, Account, MovementCommand> commandFor) {
        return transactionTemplate.execute(status -> {
            Account customer = accounts.findById(account.id()).orElseThrow();
            Account cash = accounts.findByTypeAndCurrency(AccountType.SYSTEM, CurrencyCode.TRY).orElseThrow();
            MovementCommand command = commandFor.apply(customer, cash);
            IdempotentRequest request =
                    new IdempotentRequest(owner.user().userId(), idempotencyKey, RequestFingerprint.of(command));
            FinancialTransaction tx = FinancialTransaction.pending(
                    "TEST-" + transactions.nextReferenceSequence(), command, request, createdAt);
            return transactions.saveAndFlush(tx).getId();
        });
    }

    private DepositRequest sameDeposit() {
        return new DepositRequest(account.id(), AMOUNT, null);
    }

    private TransactionStatus statusOf(UUID transactionId) {
        return transactions.findById(transactionId).orElseThrow().getStatus();
    }

    /** The locking read waits for a scheduled sweep that may still hold the row, so it sees the committed outcome. */
    private void assertFailedWithProcessingTimeout(UUID transactionId) {
        FinancialTransaction tx = transactionTemplate.execute(
                status -> transactions.findByIdForUpdate(transactionId).orElseThrow());
        assertThat(tx.getStatus()).isEqualTo(TransactionStatus.FAILED);
        assertThat(tx.getFailureCode()).isEqualTo(ErrorCode.PROCESSING_TIMEOUT);
    }

    private static void awaitQuietly(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }
}
