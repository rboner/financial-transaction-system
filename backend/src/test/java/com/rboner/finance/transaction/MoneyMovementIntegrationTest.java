package com.rboner.finance.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rboner.finance.account.Account;
import com.rboner.finance.account.AccountDtos.AccountResponse;
import com.rboner.finance.account.AccountRepository;
import com.rboner.finance.account.AccountService;
import com.rboner.finance.account.AccountStatus;
import com.rboner.finance.account.AccountType;
import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.common.money.CurrencyCode;
import com.rboner.finance.config.AppProperties;
import com.rboner.finance.support.IntegrationTest;
import com.rboner.finance.support.TestData;
import com.rboner.finance.support.TestData.CustomerWithLogin;
import com.rboner.finance.transaction.MoneyMovementService.MovementOutcome;
import com.rboner.finance.transaction.TransactionDtos.DepositRequest;
import com.rboner.finance.transaction.TransactionDtos.TransactionResponse;
import com.rboner.finance.transaction.TransactionDtos.TransferRequest;
import com.rboner.finance.transaction.TransactionDtos.WithdrawalRequest;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.support.TransactionTemplate;

class MoneyMovementIntegrationTest extends IntegrationTest {

    @Autowired
    MoneyMovementService money;

    @Autowired
    AccountService accounts;

    @Autowired
    AppProperties properties;

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    TransactionTemplate transactionTemplate;

    @Test
    void depositCreditsTheAccountAndWritesABalancedLedgerPosting() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);

        MovementOutcome outcome = money.deposit(owner.user(), TestData.key(),
                new DepositRequest(account.id(), new BigDecimal("250.75"), "salary"));

        TransactionResponse tx = outcome.transaction();
        assertThat(tx.status()).isEqualTo(TransactionStatus.SUCCESS);
        assertThat(tx.referenceNo()).matches("TRX\\d{8}-\\d{8}");
        assertThat(tx.id().version()).as("time-ordered UUIDv7").isEqualTo(7);
        assertThat(balance(account.id())).isEqualByComparingTo("250.75");
        assertThat(ledgerSum(tx.id())).isEqualByComparingTo("0");
        assertThat(entryCount(tx.id())).isEqualTo(2);
        assertThat(jdbc.sql("select balance_after from ledger_entries where transaction_id = ? and account_id = ?")
                .params(tx.id(), account.id()).query(BigDecimal.class).single()).isEqualByComparingTo("250.75");
    }

    @Test
    void referenceNumbersCarryTheIstanbulDate() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);
        clock.set("2025-12-09T21:30:00Z");

        TransactionResponse tx = money.deposit(owner.user(), TestData.key(),
                new DepositRequest(account.id(), new BigDecimal("10.00"), null)).transaction();

        assertThat(tx.referenceNo()).startsWith("TRX20251210-");
    }

    @Test
    void transferMovesMoneyBetweenCustomers() {
        CustomerWithLogin sender = data.customer();
        CustomerWithLogin receiver = data.customer();
        AccountResponse from = data.fundedAccount(sender, "500.00");
        AccountResponse to = data.account(receiver, CurrencyCode.TRY);

        TransactionResponse tx = money.transfer(sender.user(), TestData.key(),
                new TransferRequest(from.id(), to.accountNumber(), new BigDecimal("120.50"), "rent")).transaction();

        assertThat(tx.status()).isEqualTo(TransactionStatus.SUCCESS);
        assertThat(balance(from.id())).isEqualByComparingTo("379.50");
        assertThat(balance(to.id())).isEqualByComparingTo("120.50");
        assertThat(ledgerSum(tx.id())).isEqualByComparingTo("0");
    }

    @Test
    void insufficientFundsIsRecordedAsFailedWithoutMovingMoney() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.fundedAccount(owner, "100.00");

        assertThatThrownBy(() -> money.withdraw(owner.user(), TestData.key(),
                new WithdrawalRequest(account.id(), new BigDecimal("100.01"), null)))
                .isInstanceOfSatisfying(MovementFailedException.class, ex -> {
                    assertThat(ex.code()).isEqualTo(ErrorCode.INSUFFICIENT_FUNDS);
                    assertThat(ex.replayed()).isFalse();
                    TransactionResponse failed = ex.transaction();
                    assertThat(failed.status()).isEqualTo(TransactionStatus.FAILED);
                    assertThat(entryCount(failed.id())).isZero();
                });

        assertThat(balance(account.id())).isEqualByComparingTo("100.00");
        assertThat(countByStatus(account.id(), "FAILED")).isEqualTo(1);
    }

    @Test
    void movementsOnAPassiveAccountFail() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.fundedAccount(owner, "100.00");
        accounts.changeStatus(data.admin(), account.id(), AccountStatus.PASSIVE);

        assertThatThrownBy(() -> money.withdraw(owner.user(), TestData.key(),
                new WithdrawalRequest(account.id(), new BigDecimal("10.00"), null)))
                .isInstanceOfSatisfying(MovementFailedException.class, ex -> {
                    assertThat(ex.code()).isEqualTo(ErrorCode.ACCOUNT_INACTIVE);
                    assertThat(ex.transaction().status()).isEqualTo(TransactionStatus.FAILED);
                });
        assertThat(balance(account.id())).isEqualByComparingTo("100.00");
        assertThat(countByStatus(account.id(), "FAILED")).isEqualTo(1);
    }

    @Test
    void transfersBetweenDifferentCurrenciesFail() {
        CustomerWithLogin owner = data.customer();
        AccountResponse lira = data.fundedAccount(owner, "100.00");
        AccountResponse dollars = data.account(owner, CurrencyCode.USD);

        assertThatThrownBy(() -> money.transfer(owner.user(), TestData.key(),
                new TransferRequest(lira.id(), dollars.accountNumber(), new BigDecimal("10.00"), null)))
                .isInstanceOfSatisfying(MovementFailedException.class, ex -> {
                    assertThat(ex.code()).isEqualTo(ErrorCode.CURRENCY_MISMATCH);
                    assertThat(ex.transaction().status()).isEqualTo(TransactionStatus.FAILED);
                });
        assertThat(countByStatus(lira.id(), "FAILED")).isEqualTo(1);
    }

    @Test
    void amountsAboveTheSingleTransactionLimitFail() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);
        BigDecimal overLimit = properties.transactions().maxAmount().add(new BigDecimal("0.01"));

        assertThatThrownBy(() -> money.deposit(owner.user(), TestData.key(),
                new DepositRequest(account.id(), overLimit, null)))
                .isInstanceOfSatisfying(MovementFailedException.class, ex -> {
                    assertThat(ex.code()).isEqualTo(ErrorCode.AMOUNT_LIMIT_EXCEEDED);
                    assertThat(ex.transaction().status()).isEqualTo(TransactionStatus.FAILED);
                });
        assertThat(countByStatus(account.id(), "FAILED")).isEqualTo(1);
    }

    @Test
    void anAmountEqualToTheSingleTransactionLimitIsAllowed() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);
        BigDecimal limit = properties.transactions().maxAmount();

        TransactionResponse tx = money.deposit(owner.user(), TestData.key(),
                new DepositRequest(account.id(), limit, null)).transaction();

        assertThat(tx.status()).isEqualTo(TransactionStatus.SUCCESS);
        assertThat(balance(account.id())).isEqualByComparingTo(limit);
    }

    @Test
    void transferToOwnAccountIsRejectedBeforeAnythingIsRecorded() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.fundedAccount(owner, "100.00");

        assertThatThrownBy(() -> money.transfer(owner.user(), TestData.key(),
                new TransferRequest(account.id(), account.accountNumber(), BigDecimal.TEN, null)))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.code()).isEqualTo(ErrorCode.SAME_ACCOUNT));
        assertThat(countByStatus(account.id(), "FAILED")).isZero();
    }

    @Test
    void customersCannotMoveMoneyOutOfSomeoneElsesAccount() {
        CustomerWithLogin victim = data.customer();
        CustomerWithLogin attacker = data.customer();
        AccountResponse victimAccount = data.fundedAccount(victim, "100.00");
        AccountResponse attackerAccount = data.account(attacker, CurrencyCode.TRY);

        assertThatThrownBy(() -> money.withdraw(attacker.user(), TestData.key(),
                new WithdrawalRequest(victimAccount.id(), BigDecimal.TEN, null)))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.code()).isEqualTo(ErrorCode.FORBIDDEN));
        assertThatThrownBy(() -> money.transfer(attacker.user(), TestData.key(),
                new TransferRequest(victimAccount.id(), attackerAccount.accountNumber(), BigDecimal.TEN, null)))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.code()).isEqualTo(ErrorCode.FORBIDDEN));
        assertThat(balance(victimAccount.id())).isEqualByComparingTo("100.00");
        assertThat(balance(attackerAccount.id())).isZero();
        assertThat(countByStatus(victimAccount.id(), "FAILED")).isZero();
    }

    @Test
    void theCashAccountCannotBeUsedDirectly() {
        CustomerWithLogin owner = data.customer();
        AccountResponse funded = data.fundedAccount(owner, "100.00");
        AccountResponse empty = data.account(owner, CurrencyCode.TRY);
        Account cash = accountRepository.findByTypeAndCurrency(AccountType.SYSTEM, CurrencyCode.TRY).orElseThrow();

        assertThatThrownBy(() -> money.transfer(data.admin(), TestData.key(),
                new TransferRequest(cash.getId(), empty.accountNumber(), BigDecimal.TEN, null)))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.code()).isEqualTo(ErrorCode.FORBIDDEN));
        assertThatThrownBy(() -> money.transfer(owner.user(), TestData.key(),
                new TransferRequest(funded.id(), cash.getAccountNumber(), BigDecimal.TEN, null)))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.code()).isEqualTo(ErrorCode.ACCOUNT_NOT_FOUND));
        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> {
            status.setRollbackOnly();
            accounts.changeStatus(data.admin(), cash.getId(), AccountStatus.PASSIVE);
        }))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.code()).isEqualTo(ErrorCode.FORBIDDEN));
        assertThat(balance(empty.id())).isZero();
        assertThat(balance(funded.id())).isEqualByComparingTo("100.00");
        assertThat(jdbc.sql("""
                        select count(*) from transactions
                        where target_account_id = :empty or (source_account_id = :funded and type = 'TRANSFER')
                        """)
                .param("empty", empty.id()).param("funded", funded.id()).query(Integer.class).single()).isZero();
    }

    @Test
    void retryingWithTheSameKeyReturnsTheFirstResultWithoutPostingAgain() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);
        String key = TestData.key();
        DepositRequest request = new DepositRequest(account.id(), new BigDecimal("40.00"), null);

        MovementOutcome first = money.deposit(owner.user(), key, request);
        MovementOutcome retry = money.deposit(owner.user(), key, request);

        assertThat(first.replayed()).isFalse();
        assertThat(retry.replayed()).isTrue();
        assertThat(retry.transaction().id()).isEqualTo(first.transaction().id());
        assertThat(balance(account.id())).isEqualByComparingTo("40.00");
    }

    @Test
    void reusingAKeyForADifferentRequestIsRejected() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);
        String key = TestData.key();
        money.deposit(owner.user(), key, new DepositRequest(account.id(), new BigDecimal("40.00"), null));

        assertThatThrownBy(() -> money.deposit(owner.user(), key,
                new DepositRequest(account.id(), new BigDecimal("41.00"), null)))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.code()).isEqualTo(ErrorCode.IDEMPOTENCY_KEY_REUSED));
        assertThat(balance(account.id())).isEqualByComparingTo("40.00");
    }

    @Test
    void idempotencyKeysAreScopedToTheUserWhoSentThem() {
        CustomerWithLogin first = data.customer();
        CustomerWithLogin second = data.customer();
        AccountResponse firstAccount = data.account(first, CurrencyCode.TRY);
        AccountResponse secondAccount = data.account(second, CurrencyCode.TRY);
        String sharedKey = TestData.key();
        money.deposit(first.user(), sharedKey, new DepositRequest(firstAccount.id(), new BigDecimal("40.00"), null));

        MovementOutcome outcome = money.deposit(second.user(), sharedKey,
                new DepositRequest(secondAccount.id(), new BigDecimal("40.00"), null));

        assertThat(outcome.replayed()).isFalse();
        assertThat(balance(secondAccount.id())).isEqualByComparingTo("40.00");
    }

    @Test
    void retryingAFailedRequestReturnsTheSameFailure() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);
        String key = TestData.key();
        WithdrawalRequest request = new WithdrawalRequest(account.id(), BigDecimal.TEN, null);

        MovementFailedException first = recordedFailure(() -> money.withdraw(owner.user(), key, request));
        MovementFailedException retry = recordedFailure(() -> money.withdraw(owner.user(), key, request));

        assertThat(first.replayed()).isFalse();
        assertThat(retry.replayed()).isTrue();
        assertThat(retry.transaction().id()).isEqualTo(first.transaction().id());
        assertThat(countByStatus(account.id(), "FAILED")).isEqualTo(1);
    }

    @Test
    void anUnexpectedPostingErrorIsRecordedAsFailedAndReplayedOnRetry() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);
        String key = TestData.key();
        DepositRequest request = new DepositRequest(account.id(), BigDecimal.TEN, null);

        jdbc.sql("""
                create function fail_ledger_insert() returns trigger language plpgsql as $$
                begin
                    raise exception '%', repeat('x', 300);
                end;
                $$
                """).update();
        jdbc.sql("""
                create trigger trg_fail_ledger_insert before insert on ledger_entries
                for each row when (new.account_id = %d) execute function fail_ledger_insert()
                """.formatted(account.id())).update();
        try {
            assertThatThrownBy(() -> money.deposit(owner.user(), key, request))
                    .isInstanceOf(DataAccessException.class);
        } finally {
            jdbc.sql("drop trigger trg_fail_ledger_insert on ledger_entries").update();
            jdbc.sql("drop function fail_ledger_insert()").update();
        }

        UUID transactionId = jdbc.sql("select id from transactions where target_account_id = ? and status = 'FAILED'")
                .param(account.id()).query(UUID.class).single();
        assertThat(entryCount(transactionId)).isZero();
        assertThatThrownBy(() -> money.deposit(owner.user(), key, request))
                .isInstanceOfSatisfying(MovementFailedException.class, ex -> {
                    assertThat(ex.code()).isEqualTo(ErrorCode.INTERNAL_ERROR);
                    assertThat(ex.replayed()).isTrue();
                    assertThat(ex.transaction().id()).isEqualTo(transactionId);
                    assertThat(ex.transaction().failureReason()).isEqualTo(ErrorCode.INTERNAL_ERROR.defaultMessage());
                });
    }

    private MovementFailedException recordedFailure(Runnable call) {
        try {
            call.run();
        } catch (MovementFailedException ex) {
            return ex;
        }
        throw new AssertionError("expected the movement to fail");
    }

    private BigDecimal balance(Long accountId) {
        return jdbc.sql("select balance from accounts where id = ?").param(accountId).query(BigDecimal.class).single();
    }

    private BigDecimal ledgerSum(UUID transactionId) {
        return jdbc.sql("select sum(amount) from ledger_entries where transaction_id = ?")
                .param(transactionId).query(BigDecimal.class).single();
    }

    private int entryCount(UUID transactionId) {
        return jdbc.sql("select count(*) from ledger_entries where transaction_id = ?")
                .param(transactionId).query(Integer.class).single();
    }

    private int countByStatus(Long accountId, String status) {
        return jdbc.sql("""
                        select count(*) from transactions
                        where (source_account_id = :id or target_account_id = :id) and status = :status
                        """)
                .param("id", accountId).param("status", status).query(Integer.class).single();
    }
}
