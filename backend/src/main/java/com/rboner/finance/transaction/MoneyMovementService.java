package com.rboner.finance.transaction;

import com.rboner.finance.account.Account;
import com.rboner.finance.account.AccountAccess;
import com.rboner.finance.account.AccountRepository;
import com.rboner.finance.account.AccountType;
import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.common.money.CurrencyCode;
import com.rboner.finance.common.time.BusinessCalendar;
import com.rboner.finance.security.CurrentUser;
import com.rboner.finance.transaction.TransactionDtos.DepositRequest;
import com.rboner.finance.transaction.TransactionDtos.TransactionResponse;
import com.rboner.finance.transaction.TransactionDtos.TransferRequest;
import com.rboner.finance.transaction.TransactionDtos.WithdrawalRequest;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

/**
 * Entry point for every money movement. The flow follows the payment-system pattern of tracking state first:
 * <ol>
 *     <li>An Idempotency-Key seen before returns the stored outcome instead of moving money again.</li>
 *     <li>The request is committed as PENDING in its own short transaction.</li>
 *     <li>A second transaction locks the accounts and checks the rules. It either moves the money and flips the
 *     status to SUCCESS, or marks the row FAILED without touching any balance, so failed attempts stay visible in
 *     history and statistics.</li>
 * </ol>
 */
@Service
public class MoneyMovementService {

    private static final Logger log = LoggerFactory.getLogger(MoneyMovementService.class);
    private static final DateTimeFormatter REFERENCE_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    private final AccountRepository accounts;
    private final AccountAccess accountAccess;
    private final TransactionRepository transactions;
    private final LedgerPostingService ledgerPosting;
    private final AccountDirectory accountDirectory;
    private final MovementMetrics metrics;
    private final TransactionTemplate transactionTemplate;
    private final BusinessCalendar calendar;
    private final Clock clock;

    public MoneyMovementService(AccountRepository accounts, AccountAccess accountAccess,
                                TransactionRepository transactions, LedgerPostingService ledgerPosting,
                                AccountDirectory accountDirectory, MovementMetrics metrics,
                                PlatformTransactionManager transactionManager, BusinessCalendar calendar,
                                Clock clock) {
        this.accounts = accounts;
        this.accountAccess = accountAccess;
        this.transactions = transactions;
        this.ledgerPosting = ledgerPosting;
        this.accountDirectory = accountDirectory;
        this.metrics = metrics;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.calendar = calendar;
        this.clock = clock;
    }

    public MovementOutcome deposit(CurrentUser user, String idempotencyKey, DepositRequest request) {
        Account account = findAccount(request.accountId());
        accountAccess.requireOperable(user, account);
        Account cash = cashAccount(account.getCurrency());
        return execute(user, idempotencyKey,
                MovementCommand.deposit(cash, account, request.amount(), clean(request.description())));
    }

    public MovementOutcome withdraw(CurrentUser user, String idempotencyKey, WithdrawalRequest request) {
        Account account = findAccount(request.accountId());
        accountAccess.requireOperable(user, account);
        Account cash = cashAccount(account.getCurrency());
        return execute(user, idempotencyKey,
                MovementCommand.withdrawal(account, cash, request.amount(), clean(request.description())));
    }

    public MovementOutcome transfer(CurrentUser user, String idempotencyKey, TransferRequest request) {
        Account source = findAccount(request.fromAccountId());
        accountAccess.requireOperable(user, source);
        Account target = accounts.findByAccountNumber(request.toAccountNumber())
                .filter(account -> account.getType() == AccountType.CUSTOMER)
                .orElseThrow(() -> ApiException.notFound(ErrorCode.ACCOUNT_NOT_FOUND, request.toAccountNumber()));
        if (source.getId().equals(target.getId())) {
            throw new ApiException(ErrorCode.SAME_ACCOUNT);
        }
        return execute(user, idempotencyKey,
                MovementCommand.transfer(source, target, request.amount(), clean(request.description())));
    }

    private MovementOutcome execute(CurrentUser user, String idempotencyKey, MovementCommand command) {
        IdempotentRequest request = new IdempotentRequest(user.userId(), idempotencyKey, RequestFingerprint.of(command));
        Optional<FinancialTransaction> previous = findPrevious(request);
        if (previous.isPresent()) {
            return replay(previous.get(), request);
        }

        UUID transactionId;
        try {
            transactionId = transactionTemplate.execute(status -> registerPending(request, command));
        } catch (DataIntegrityViolationException concurrentDuplicate) {
            return findPrevious(request)
                    .map(existing -> replay(existing, request))
                    .orElseThrow(() -> concurrentDuplicate);
        }
        return post(transactionId, command.type());
    }

    private Optional<FinancialTransaction> findPrevious(IdempotentRequest request) {
        return transactions.findByInitiatedByAndIdempotencyKey(request.userId(), request.key());
    }

    private UUID registerPending(IdempotentRequest request, MovementCommand command) {
        FinancialTransaction tx = FinancialTransaction.pending(nextReferenceNo(), command, request, clock.instant());
        transactions.saveAndFlush(tx);
        return tx.getId();
    }

    private MovementOutcome post(UUID transactionId, TransactionType type) {
        Timer.Sample timing = metrics.start();
        try {
            transactionTemplate.executeWithoutResult(status -> ledgerPosting.post(transactionId));
        } catch (PessimisticLockingFailureException lockTimeout) {
            markFailed(transactionId, ErrorCode.LOCK_TIMEOUT, "Account lock could not be acquired in time");
        } catch (RuntimeException unexpected) {
            if (markFailedQuietly(transactionId, unexpected)) {
                metrics.failed(type, ErrorCode.INTERNAL_ERROR);
            }
            throw unexpected;
        }
        TransactionResponse result = load(transactionId);
        metrics.finished(result, timing);
        if (result.status() == TransactionStatus.FAILED) {
            log.warn("Transaction {} {} {} {} failed with {}: {}", result.referenceNo(), result.type(),
                    result.amount(), result.currency(), result.failureCode(), result.failureReason());
        } else {
            log.info("Transaction {} {} {} {} finished as {}", result.referenceNo(), result.type(), result.amount(),
                    result.currency(), result.status());
        }
        return outcome(result, false);
    }

    private MovementOutcome replay(FinancialTransaction existing, IdempotentRequest request) {
        if (!request.matches(existing)) {
            throw new ApiException(ErrorCode.IDEMPOTENCY_KEY_REUSED);
        }
        if (existing.isPending()) {
            throw new ApiException(ErrorCode.TRANSACTION_IN_PROGRESS);
        }
        return outcome(load(existing.getId()), true);
    }

    /**
     * A FAILED transaction is reported as an error whose body carries the recorded transaction, so the client
     * can show the reference number and retrying the same key returns the same answer.
     */
    private static MovementOutcome outcome(TransactionResponse transaction, boolean replayed) {
        if (transaction.status() == TransactionStatus.FAILED) {
            throw new MovementFailedException(transaction, replayed);
        }
        return new MovementOutcome(transaction, replayed);
    }

    private boolean markFailed(UUID transactionId, ErrorCode code, String reason) {
        Boolean marked = transactionTemplate.execute(status -> transactions.findByIdForUpdate(transactionId)
                .filter(FinancialTransaction::isPending)
                .map(tx -> {
                    tx.markFailed(code, reason, clock.instant());
                    return true;
                })
                .orElse(false));
        return Boolean.TRUE.equals(marked);
    }

    /** The original failure is what the caller sees; a failure to record it travels along as a suppressed cause. */
    private boolean markFailedQuietly(UUID transactionId, RuntimeException cause) {
        try {
            return markFailed(transactionId, ErrorCode.INTERNAL_ERROR, ErrorCode.INTERNAL_ERROR.defaultMessage());
        } catch (RuntimeException secondary) {
            cause.addSuppressed(secondary);
            log.error("Could not mark transaction {} as failed; the pending sweeper will close it",
                    transactionId, secondary);
            return false;
        }
    }

    private TransactionResponse load(UUID transactionId) {
        return transactionTemplate.execute(status -> transactions.findById(transactionId)
                .map(tx -> TransactionResponse.from(tx, accountDirectory.forTransactions(List.of(tx))))
                .orElseThrow(() -> ApiException.notFound(ErrorCode.TRANSACTION_NOT_FOUND, transactionId)));
    }

    private String nextReferenceNo() {
        return "TRX" + calendar.today().format(REFERENCE_DATE) + "-"
                + String.format("%08d", transactions.nextReferenceSequence());
    }

    private Account findAccount(Long accountId) {
        return accounts.findById(accountId)
                .orElseThrow(() -> ApiException.notFound(ErrorCode.ACCOUNT_NOT_FOUND, accountId));
    }

    private Account cashAccount(CurrencyCode currency) {
        return accounts.findByTypeAndCurrency(AccountType.SYSTEM, currency)
                .orElseThrow(() -> new IllegalStateException("No system cash account for " + currency));
    }

    private static String clean(String description) {
        return StringUtils.hasText(description) ? description.trim() : null;
    }

    public record MovementOutcome(TransactionResponse transaction, boolean replayed) {
    }
}
