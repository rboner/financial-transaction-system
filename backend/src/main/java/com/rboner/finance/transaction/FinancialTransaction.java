package com.rboner.finance.transaction;

import com.rboner.finance.account.Account;
import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.common.money.CurrencyCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/**
 * One money movement request and its outcome. The row is written as PENDING before any money moves and only its
 * outcome (status, failure, completion time) may change afterwards; a database trigger enforces that.
 */
@Entity
@Table(name = "transactions")
class FinancialTransaction implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(name = "reference_no", nullable = false, updatable = false, length = 30)
    private String referenceNo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private TransactionType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionStatus status;

    @Column(nullable = false, updatable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 3)
    private CurrencyCode currency;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_account_id", nullable = false, updatable = false)
    private Account sourceAccount;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "target_account_id", nullable = false, updatable = false)
    private Account targetAccount;

    @Column(updatable = false)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_code", length = 50)
    private ErrorCode failureCode;

    @Column(name = "failure_reason")
    private String failureReason;

    @Column(name = "idempotency_key", nullable = false, updatable = false, length = 100)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, updatable = false, length = 64)
    private String requestHash;

    @Column(name = "initiated_by", nullable = false, updatable = false)
    private Long initiatedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Transient
    private boolean isNew = true;

    protected FinancialTransaction() {
    }

    static FinancialTransaction pending(UUID id, String referenceNo, MovementCommand command, Account source,
                                        Account target, IdempotentRequest request, Instant now) {
        FinancialTransaction tx = new FinancialTransaction();
        tx.id = id;
        tx.referenceNo = referenceNo;
        tx.type = command.type();
        tx.status = TransactionStatus.PENDING;
        tx.amount = command.amount();
        tx.currency = source.getCurrency();
        tx.sourceAccount = source;
        tx.targetAccount = target;
        tx.description = command.description();
        tx.idempotencyKey = request.key();
        tx.requestHash = request.fingerprint();
        tx.initiatedBy = request.userId();
        tx.createdAt = now;
        return tx;
    }

    void markSucceeded(Instant now) {
        requirePending();
        status = TransactionStatus.SUCCESS;
        completedAt = now;
    }

    void markFailed(ErrorCode code, String reason, Instant now) {
        Objects.requireNonNull(code, "code");
        requirePending();
        status = TransactionStatus.FAILED;
        failureCode = code;
        failureReason = reason;
        completedAt = now;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    void markPersisted() {
        isNew = false;
    }

    boolean isPending() {
        return status == TransactionStatus.PENDING;
    }

    private void requirePending() {
        if (!isPending()) {
            throw new IllegalStateException("Transaction " + referenceNo + " is already " + status);
        }
    }

    @Override
    public UUID getId() {
        return id;
    }

    public String getReferenceNo() {
        return referenceNo;
    }

    public TransactionType getType() {
        return type;
    }

    public TransactionStatus getStatus() {
        return status;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public CurrencyCode getCurrency() {
        return currency;
    }

    public Account getSourceAccount() {
        return sourceAccount;
    }

    public Account getTargetAccount() {
        return targetAccount;
    }

    public String getDescription() {
        return description;
    }

    public ErrorCode getFailureCode() {
        return failureCode;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public String getRequestHash() {
        return requestHash;
    }

    public Long getInitiatedBy() {
        return initiatedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    @Override
    public String toString() {
        return "Transaction[" + referenceNo + ", " + type + ", " + status + ", " + amount + " " + currency
                + (failureCode == null ? "" : ", " + failureCode) + "]";
    }
}
