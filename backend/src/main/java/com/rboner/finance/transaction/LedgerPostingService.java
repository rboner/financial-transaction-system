package com.rboner.finance.transaction;

import com.rboner.finance.account.Account;
import com.rboner.finance.account.AccountRepository;
import com.rboner.finance.config.AppProperties;
import com.rboner.finance.transaction.PostingRules.Rejection;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Settles one PENDING transaction inside a single database transaction: either balances, both ledger entries and
 * the SUCCESS status commit together, or a business rule rejects it and only the FAILED status commits.
 */
@Component
class LedgerPostingService {

    private final TransactionRepository transactions;
    private final AccountRepository accounts;
    private final LedgerEntryRepository ledgerEntries;
    private final EntityManager entityManager;
    private final PostingRules rules;
    private final AppProperties properties;
    private final Clock clock;

    LedgerPostingService(TransactionRepository transactions, AccountRepository accounts,
                         LedgerEntryRepository ledgerEntries, EntityManager entityManager, PostingRules rules,
                         AppProperties properties, Clock clock) {
        this.transactions = transactions;
        this.accounts = accounts;
        this.ledgerEntries = ledgerEntries;
        this.entityManager = entityManager;
        this.rules = rules;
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

        long sourceId = tx.getSourceAccountId();
        long targetId = tx.getTargetAccountId();
        TransactionType type = tx.getType();
        Account source;
        Account target;
        if (sourceId < targetId) {
            source = lockUnlessCash(sourceId, type.sourceIsCash());
            target = lockUnlessCash(targetId, type.targetIsCash());
        } else {
            target = lockUnlessCash(targetId, type.targetIsCash());
            source = lockUnlessCash(sourceId, type.sourceIsCash());
        }

        Instant now = clock.instant();
        Optional<Rejection> rejection = rules.check(tx.getAmount(), source, target);
        if (rejection.isPresent()) {
            tx.markFailed(rejection.get().code(), rejection.get().reason(), now);
            return;
        }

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
     * Customer accounts are locked with PESSIMISTIC_WRITE, which Hibernate renders on PostgreSQL as
     * SELECT ... FOR NO KEY UPDATE, always in ascending id order, so two opposite transfers between the same accounts
     * wait for each other instead of deadlocking. This lock does not conflict with the FOR KEY SHARE locks that
     * foreign-key checks take when a movement is registered, so registration never waits on a posting's account locks.
     * The lock is taken by the first read of the row in this transaction, so the balance we validate is the one we
     * update. System cash accounts are read without a lock: every deposit and withdrawal touches them, and locking
     * them would serialize all traffic of a currency on one row. Their balance is derived from the ledger instead of
     * being updated here.
     */
    private Account lockUnlessCash(Long accountId, boolean systemCash) {
        return (systemCash ? accounts.findById(accountId) : accounts.findByIdForUpdate(accountId))
                .orElseThrow(() -> new IllegalStateException("Account " + accountId + " does not exist"));
    }

    private void applyLockTimeout() {
        entityManager.createNativeQuery("select set_config('lock_timeout', :timeout, true)")
                .setParameter("timeout", properties.transactions().lockTimeout().toMillis() + "ms")
                .getSingleResult();
    }
}
