package com.rboner.finance.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rboner.finance.account.AccountDtos.AccountResponse;
import com.rboner.finance.account.AccountRepository;
import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.common.money.CurrencyCode;
import com.rboner.finance.customer.CustomerDtos.CreateCustomerRequest;
import com.rboner.finance.customer.CustomerService;
import com.rboner.finance.security.CurrentUser;
import com.rboner.finance.support.IntegrationTest;
import com.rboner.finance.support.TestData;
import com.rboner.finance.support.TestData.CustomerWithLogin;
import com.rboner.finance.transaction.TransactionDtos.DepositRequest;
import com.rboner.finance.transaction.TransactionDtos.TransferRequest;
import com.rboner.finance.transaction.TransactionDtos.WithdrawalRequest;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

class ConcurrencyIntegrationTest extends IntegrationTest {

    private static final int THREADS = 16;

    @Autowired
    MoneyMovementService money;

    @Autowired
    CustomerService customers;

    @Autowired
    AccountRepository accounts;

    @Autowired
    TransactionTemplate transactionTemplate;

    @Test
    void opposingTransfersBetweenTheSameAccountsNeitherDeadlockNorLoseMoney() throws Exception {
        CustomerWithLogin alice = data.customer();
        CustomerWithLogin bob = data.customer();
        AccountResponse aliceAccount = data.fundedAccount(alice, "1000.00");
        AccountResponse bobAccount = data.fundedAccount(bob, "1000.00");
        Map<ErrorCode, AtomicInteger> failures = new ConcurrentHashMap<>();

        List<Callable<Void>> tasks = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            boolean aliceToBob = i % 2 == 0;
            BigDecimal amount = BigDecimal.valueOf(ThreadLocalRandom.current().nextInt(1, 40));
            tasks.add(() -> {
                try {
                    if (aliceToBob) {
                        money.transfer(alice.user(), TestData.key(), new TransferRequest(
                                aliceAccount.id(), bobAccount.accountNumber(), amount, null));
                    } else {
                        money.transfer(bob.user(), TestData.key(), new TransferRequest(
                                bobAccount.id(), aliceAccount.accountNumber(), amount, null));
                    }
                } catch (ApiException ex) {
                    failures.computeIfAbsent(ex.code(), code -> new AtomicInteger()).incrementAndGet();
                }
                return null;
            });
        }
        runConcurrently(tasks);

        assertThat(failures.keySet()).isSubsetOf(ErrorCode.INSUFFICIENT_FUNDS);
        BigDecimal aliceBalance = balance(aliceAccount.id());
        BigDecimal bobBalance = balance(bobAccount.id());
        assertThat(aliceBalance.add(bobBalance)).isEqualByComparingTo("2000.00");
        assertThat(aliceBalance).isNotNegative();
        assertThat(bobBalance).isNotNegative();
        assertThat(aliceBalance).isEqualByComparingTo(ledgerBalance(aliceAccount.id()));
        assertThat(bobBalance).isEqualByComparingTo(ledgerBalance(bobAccount.id()));
        assertThat(pendingCount(aliceAccount.id())).isZero();
    }

    @Test
    void concurrentWithdrawalsCannotOverdrawAnAccount() throws Exception {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.fundedAccount(owner, "100.00");
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger insufficient = new AtomicInteger();

        List<Callable<Void>> tasks = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            tasks.add(() -> {
                try {
                    money.withdraw(owner.user(), TestData.key(),
                            new WithdrawalRequest(account.id(), new BigDecimal("10.00"), null));
                    succeeded.incrementAndGet();
                } catch (ApiException ex) {
                    assertThat(ex.code()).isEqualTo(ErrorCode.INSUFFICIENT_FUNDS);
                    insufficient.incrementAndGet();
                }
                return null;
            });
        }
        runConcurrently(tasks);

        assertThat(succeeded.get()).isEqualTo(10);
        assertThat(insufficient.get()).isEqualTo(40);
        assertThat(balance(account.id())).isEqualByComparingTo("0.00");
        assertThat(ledgerBalance(account.id())).isEqualByComparingTo("0.00");
    }

    @Test
    void theSameKeySentConcurrentlyMovesMoneyOnce() throws Exception {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);
        String key = TestData.key();
        DepositRequest request = new DepositRequest(account.id(), new BigDecimal("25.00"), null);
        AtomicInteger created = new AtomicInteger();

        List<Callable<Void>> tasks = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            tasks.add(() -> {
                try {
                    if (!money.deposit(owner.user(), key, request).replayed()) {
                        created.incrementAndGet();
                    }
                } catch (ApiException ex) {
                    assertThat(ex.code()).isEqualTo(ErrorCode.TRANSACTION_IN_PROGRESS);
                }
                return null;
            });
        }
        runConcurrently(tasks);

        assertThat(created.get()).isEqualTo(1);
        assertThat(balance(account.id())).isEqualByComparingTo("25.00");
        assertThat(jdbc.sql("select count(*) from transactions where target_account_id = ?")
                .param(account.id()).query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void aWithdrawalThatCannotLockItsAccountInTimeIsRecordedAsLockTimeout() throws Exception {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.fundedAccount(owner, "100.00");
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newSingleThreadExecutor()) {
            Future<?> otherPosting = pool.submit(() -> transactionTemplate.executeWithoutResult(status -> {
                accounts.findByIdForUpdate(account.id()).orElseThrow();
                locked.countDown();
                awaitQuietly(release);
            }));
            try {
                assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();
                assertThatThrownBy(() -> money.withdraw(owner.user(), TestData.key(),
                        new WithdrawalRequest(account.id(), new BigDecimal("10.00"), null)))
                        .isInstanceOfSatisfying(MovementFailedException.class, ex -> {
                            assertThat(ex.code()).isEqualTo(ErrorCode.LOCK_TIMEOUT);
                            assertThat(ex.transaction().status()).isEqualTo(TransactionStatus.FAILED);
                        });
            } finally {
                release.countDown();
            }
            otherPosting.get(10, TimeUnit.SECONDS);
        }

        assertThat(balance(account.id())).isEqualByComparingTo("100.00");
        assertThat(ledgerBalance(account.id())).isEqualByComparingTo("100.00");
    }

    @Test
    void concurrentSignupsWithTheSameEmailCreateOneCustomerAndRejectTheRest() throws Exception {
        CurrentUser admin = data.admin();
        String email = "race_" + TestData.key().substring(0, 8) + "@example.com";
        AtomicInteger created = new AtomicInteger();
        Queue<ErrorCode> rejections = new ConcurrentLinkedQueue<>();

        List<Callable<Void>> tasks = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            String username = "race_" + TestData.key().substring(0, 8);
            tasks.add(() -> {
                try {
                    customers.create(admin, new CreateCustomerRequest(
                            "Race", "Customer", email, null, username, TestData.PASSWORD));
                    created.incrementAndGet();
                } catch (ApiException ex) {
                    rejections.add(ex.code());
                }
                return null;
            });
        }
        runConcurrently(tasks);

        assertThat(created.get()).isEqualTo(1);
        assertThat(rejections).hasSize(4).containsOnly(ErrorCode.EMAIL_ALREADY_EXISTS);
        assertThat(jdbc.sql("select count(*) from customers where email = ?")
                .param(email).query(Integer.class).single()).isEqualTo(1);
    }

    private static void runConcurrently(List<Callable<Void>> tasks) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(THREADS)) {
            List<Future<Void>> futures = new ArrayList<>();
            for (Callable<Void> task : tasks) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            start.countDown();
            for (Future<Void> future : futures) {
                future.get(60, TimeUnit.SECONDS);
            }
        }
    }

    private static void awaitQuietly(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private BigDecimal balance(Long accountId) {
        return jdbc.sql("select balance from accounts where id = ?").param(accountId).query(BigDecimal.class).single();
    }

    private BigDecimal ledgerBalance(Long accountId) {
        return jdbc.sql("select coalesce(sum(amount), 0) from ledger_entries where account_id = ?")
                .param(accountId).query(BigDecimal.class).single();
    }

    private int pendingCount(Long accountId) {
        return jdbc.sql("""
                        select count(*) from transactions
                        where (source_account_id = :id or target_account_id = :id) and status = 'PENDING'
                        """)
                .param("id", accountId).query(Integer.class).single();
    }
}
