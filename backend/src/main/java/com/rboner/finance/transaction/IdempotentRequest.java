package com.rboner.finance.transaction;

import java.util.Objects;

/**
 * Who sent a money request, under which Idempotency-Key, and the fingerprint of what it asked for. These three
 * travel together; grouping them keeps two adjacent strings out of every signature that passes the request along.
 */
record IdempotentRequest(long userId, String key, String fingerprint) {

    IdempotentRequest {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(fingerprint, "fingerprint");
    }

    boolean matches(FinancialTransaction existing) {
        return existing.getRequestHash().equals(fingerprint);
    }
}
