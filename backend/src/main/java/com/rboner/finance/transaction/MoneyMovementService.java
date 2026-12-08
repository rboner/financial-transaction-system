package com.rboner.finance.transaction;

import com.rboner.finance.account.Account;
import com.rboner.finance.account.AccountAccess;
import com.rboner.finance.account.AccountRepository;
import com.rboner.finance.account.AccountType;
import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.common.id.UuidV7;
import com.rboner.finance.common.money.CurrencyCode;
import com.rboner.finance.config.AppProperties;
import com.rboner.finance.security.CurrentUser;
import com.rboner.finance.transaction.TransactionDtos.DepositRequest;
import com.rboner.finance.transaction.TransactionDtos.TransactionResponse;
import com.rboner.finance.transaction.TransactionDtos.TransferRequest;
import com.rboner.finance.transaction.TransactionDtos.WithdrawalRequest;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;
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
 *     <li>The money is posted in a second transaction that also flips the status to SUCCESS.</li>
 *     <li>If a business rule rejects the posting, it rolls back and the PENDING row is marked FAILED, so failed
 *     attempts stay visible in history and statistics.</li>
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
    private final TransactionTemplate transactionTemplate;
    private final AppProperties properties;
    private final Clock clock;

    public MoneyMovementService(AccountRepository accounts, AccountAccess accountAccess,
                                TransactionRepository transactions, LedgerPostingService ledgerPosting,
                                PlatformTransactionManager transactionManager, AppProperties properties,
                                Clock clock) {
        this.accounts = accounts;
        this.accountAccess = accountAccess;
        this.transactions = transactions;
        this.ledgerPosting = ledgerPosting;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.properties = properties;
        this.clock = clock;
    }

    public MovementOutcome deposit(CurrentUser user, String idempotencyKey, DepositRequest request) {
        Account account = findAccount(request.accountId());
        accountAccess.requireOperable(user, account);
        Account cash = cashAccount(account.getCurrency());
        return execute(user, idempotencyKey, new MovementCommand(TransactionType.DEPOSIT, cash.getId(),
                account.getId(), request.amount(), clean(request.description())));
    }

    public MovementOutcome withdraw(CurrentUser user, String idempotencyKey, WithdrawalRequest request) {
        Account account = findAccount(request.accountId());
        accountAccess.requireOperable(user, account);
        Account cash = cashAccount(account.getCurrency());
        return execute(user, idempotencyKey, new MovementCommand(TransactionType.WITHDRAWAL, account.getId(),
                cash.getId(), request.amount(), clean(request.description())));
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
        return execute(user, idempotencyKey, new MovementCommand(TransactionType.TRANSFER, source.getId(),
                target.getId(), request.amount(), clean(request.description())));
    }

    private MovementOutcome execute(CurrentUser user, String idempotencyKey, MovementCommand command) {
        String fingerprint = RequestFingerprint.of(command);
        Optional<FinancialTransaction> previous =
                transactions.findByInitiatedByAndIdempotencyKey(user.userId(), idempotencyKey);
        if (previous.isPresent()) {
            return replay(previous.get(), fingerprint);
        }

        UUID transactionId;
        try {
            transactionId = transactionTemplate.execute(status ->
                    registerPending(user, idempotencyKey, fingerprint, command));
        } catch (DataIntegrityViolationException concurrentDuplicate) {
            return transactions.findByInitiatedByAndIdempotencyKey(user.userId(), idempotencyKey)
                    .map(existing -> replay(existing, fingerprint))
                    .orElseThrow(() -> concurrentDuplicate);
        }
        return post(transactionId);
    }

    private UUID registerPending(CurrentUser user, String idempotencyKey, String fingerprint,
                                 MovementCommand command) {
        Account source = accounts.getReferenceById(command.sourceAccountId());
        Account target = accounts.getReferenceById(command.targetAccountId());
        FinancialTransaction tx = FinancialTransaction.pending(UuidV7.generate(), nextReferenceNo(), command,
                source, target, idempotencyKey, fingerprint, user.userId(), clock.instant());
        transactions.saveAndFlush(tx);
        return tx.getId();
    }

    private MovementOutcome post(UUID transactionId) {
        try {
            transactionTemplate.executeWithoutResult(status -> ledgerPosting.post(transactionId));
        } catch (MovementRejectedException rejection) {
            markFailed(transactionId, rejection.code(), rejection.getMessage());
        } catch (PessimisticLockingFailureException lockTimeout) {
            markFailed(transactionId, ErrorCode.LOCK_TIMEOUT, "Account lock could not be acquired in time");
        } catch (RuntimeException unexpected) {
            markFailedQuietly(transactionId);
            throw unexpected;
        }
        TransactionResponse result = load(transactionId);
        log.info("Transaction {} {} {} {} finished as {}", result.referenceNo(), result.type(), result.amount(),
                result.currency(), result.status());
        return outcome(result, false);
    }

    private MovementOutcome replay(FinancialTransaction existing, String fingerprint) {
        if (!existing.getRequestHash().equals(fingerprint)) {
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
            throw new ApiException(transaction.failureCode(), transaction.failureReason(),
                    Map.of("transaction", transaction, "replayed", replayed));
        }
        return new MovementOutcome(transaction, replayed);
    }

    private void markFailed(UUID transactionId, ErrorCode code, String reason) {
        transactionTemplate.executeWithoutResult(status -> transactions.findByIdForUpdate(transactionId)
                .filter(FinancialTransaction::isPending)
                .ifPresent(tx -> tx.markFailed(code, reason, clock.instant())));
        log.warn("Transaction {} failed with {}: {}", transactionId, code, reason);
    }

    private void markFailedQuietly(UUID transactionId) {
        try {
            markFailed(transactionId, ErrorCode.INTERNAL_ERROR, "Unexpected error while posting");
        } catch (RuntimeException ignored) {
            log.error("Could not mark transaction {} as failed; the pending sweeper will close it", transactionId);
        }
    }

    private TransactionResponse load(UUID transactionId) {
        return transactionTemplate.execute(status -> transactions.findWithAccounts(transactionId)
                .map(TransactionResponse::from)
                .orElseThrow(() -> ApiException.notFound(ErrorCode.TRANSACTION_NOT_FOUND, transactionId)));
    }

    private String nextReferenceNo() {
        LocalDate today = LocalDate.now(clock.withZone(properties.reporting().timeZone()));
        return "TRX" + today.format(REFERENCE_DATE) + "-" + String.format("%08d", transactions.nextReferenceSequence());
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
