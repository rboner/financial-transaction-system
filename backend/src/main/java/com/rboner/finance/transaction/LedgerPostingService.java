package com.rboner.finance.transaction;

import com.rboner.finance.account.Account;
import com.rboner.finance.account.AccountRepository;
import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.config.AppProperties;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Moves the money of one PENDING transaction inside a single database transaction: balances, both ledger entries
 * and the SUCCESS status commit together or not at all.
 */
@Component
class LedgerPostingService {

    private final TransactionRepository transactions;
    private final AccountRepository accounts;
    private final LedgerEntryRepository ledgerEntries;
    private final EntityManager entityManager;
    private final AppProperties properties;
    private final Clock clock;

    LedgerPostingService(TransactionRepository transactions, AccountRepository accounts,
                         LedgerEntryRepository ledgerEntries, EntityManager entityManager, AppProperties properties,
                         Clock clock) {
        this.transactions = transactions;
        this.accounts = accounts;
        this.ledgerEntries = ledgerEntries;
        this.entityManager = entityManager;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void post(UUID transactionId) {
        applyLockTimeout();
        FinancialTransaction tx = transactions.findByIdForUpdate(transactionId)
                .orElseThrow(() -> new IllegalStateException("Transaction " + transactionId + " does not exist"));
        if (!tx.isPending()) {
            return;
        }

        Long sourceId = tx.getSourceAccount().getId();
        Long targetId = tx.getTargetAccount().getId();
        boolean sourceIsCash = tx.getType() == TransactionType.DEPOSIT;
        boolean targetIsCash = tx.getType() == TransactionType.WITHDRAWAL;
        Account source;
        Account target;
        if (sourceId < targetId) {
            source = load(sourceId, sourceIsCash);
            target = load(targetId, targetIsCash);
        } else {
            target = load(targetId, targetIsCash);
            source = load(sourceId, sourceIsCash);
        }

        validate(tx, source, target);

        Instant now = clock.instant();
        if (!source.isSystem()) {
            source.withdraw(tx.getAmount(), now);
        }
        if (!target.isSystem()) {
            target.deposit(tx.getAmount(), now);
        }
        ledgerEntries.save(LedgerEntry.debit(tx, source, now));
        ledgerEntries.save(LedgerEntry.credit(tx, target, now));
        tx.markSucceeded(now);
    }

    /**
     * Customer accounts are locked with SELECT ... FOR UPDATE, always in ascending id order, so two opposite
     * transfers between the same accounts wait for each other instead of deadlocking. System cash accounts are
     * read without a lock: every deposit and withdrawal touches them, and locking them would serialize all
     * traffic of a currency on one row. Their balance is derived from the ledger instead of being updated here. The lock is taken by the first read
     * of the row in this transaction, so the balance we validate is the one we update.
     */
    private Account load(Long accountId, boolean systemCash) {
        return (systemCash ? accounts.findById(accountId) : accounts.findByIdForUpdate(accountId))
                .orElseThrow(() -> new IllegalStateException("Account " + accountId + " does not exist"));
    }

    private void validate(FinancialTransaction tx, Account source, Account target) {
        BigDecimal amount = tx.getAmount();
        if (amount.compareTo(properties.transactions().maxAmount()) > 0) {
            throw new MovementRejectedException(ErrorCode.AMOUNT_LIMIT_EXCEEDED,
                    "Amount " + amount + " exceeds the limit of " + properties.transactions().maxAmount());
        }
        if (!source.isActive()) {
            throw new MovementRejectedException(ErrorCode.ACCOUNT_INACTIVE,
                    "Account " + source.getAccountNumber() + " is not active");
        }
        if (!target.isActive()) {
            throw new MovementRejectedException(ErrorCode.ACCOUNT_INACTIVE,
                    "Account " + target.getAccountNumber() + " is not active");
        }
        if (source.getCurrency() != target.getCurrency()) {
            throw new MovementRejectedException(ErrorCode.CURRENCY_MISMATCH,
                    "Cannot move " + source.getCurrency() + " into a " + target.getCurrency() + " account");
        }
        if (!source.isSystem() && !source.canCover(amount)) {
            throw new MovementRejectedException(ErrorCode.INSUFFICIENT_FUNDS,
                    "Account " + source.getAccountNumber() + " balance is not sufficient for " + amount);
        }
    }

    private void applyLockTimeout() {
        entityManager.createNativeQuery("select set_config('lock_timeout', :timeout, true)")
                .setParameter("timeout", properties.transactions().lockTimeout().toMillis() + "ms")
                .getSingleResult();
    }
}
