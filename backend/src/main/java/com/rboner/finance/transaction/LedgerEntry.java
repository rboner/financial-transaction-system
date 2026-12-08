package com.rboner.finance.transaction;

import com.rboner.finance.account.Account;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * One side of a double-entry posting. Every successful transaction writes exactly one DEBIT and one CREDIT whose
 * signed amounts sum to zero. Rows are append-only.
 */
@Entity
@Table(name = "ledger_entries")
public class LedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id", nullable = false, updatable = false)
    private FinancialTransaction transaction;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false, updatable = false)
    private Account account;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 6)
    private EntryDirection direction;

    @Column(nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "balance_after", updatable = false, precision = 19, scale = 2)
    private BigDecimal balanceAfter;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected LedgerEntry() {
    }

    private LedgerEntry(FinancialTransaction transaction, Account account, EntryDirection direction,
                        BigDecimal signedAmount, Instant now) {
        this.transaction = transaction;
        this.account = account;
        this.direction = direction;
        this.amount = signedAmount;
        this.balanceAfter = account.isSystem() ? null : account.getBalance();
        this.createdAt = now;
    }

    static LedgerEntry debit(FinancialTransaction transaction, Account account, Instant now) {
        return new LedgerEntry(transaction, account, EntryDirection.DEBIT, transaction.getAmount().negate(), now);
    }

    static LedgerEntry credit(FinancialTransaction transaction, Account account, Instant now) {
        return new LedgerEntry(transaction, account, EntryDirection.CREDIT, transaction.getAmount(), now);
    }

    public Long getId() {
        return id;
    }

    public FinancialTransaction getTransaction() {
        return transaction;
    }

    public Account getAccount() {
        return account;
    }

    public EntryDirection getDirection() {
        return direction;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getBalanceAfter() {
        return balanceAfter;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /** The transaction and account are lazy, so only this entry's own columns are printed. */
    @Override
    public String toString() {
        return "LedgerEntry[" + id + ", " + direction + ", " + amount + ", balanceAfter=" + balanceAfter + "]";
    }
}
