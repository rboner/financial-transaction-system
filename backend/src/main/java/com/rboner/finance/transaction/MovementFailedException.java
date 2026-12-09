package com.rboner.finance.transaction;

import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.transaction.TransactionDtos.TransactionResponse;
import java.util.Map;

/**
 * A money movement that was recorded as FAILED. Carries the recorded transaction so callers can show its reference
 * number, and whether this answer is the replay of an earlier request with the same Idempotency-Key.
 */
public final class MovementFailedException extends ApiException {

    private static final long serialVersionUID = 1L;

    private final transient TransactionResponse transaction;
    private final boolean replayed;

    MovementFailedException(TransactionResponse transaction, boolean replayed) {
        super(transaction.failureCode(), transaction.failureReason(),
                Map.of("transaction", transaction, "replayed", replayed));
        this.transaction = transaction;
        this.replayed = replayed;
    }

    public TransactionResponse transaction() {
        return transaction;
    }

    public boolean replayed() {
        return replayed;
    }
}
