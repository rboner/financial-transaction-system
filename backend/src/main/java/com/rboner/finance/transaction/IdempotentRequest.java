package com.rboner.finance.transaction;

import java.util.Objects;

/**
 * Who sent a money request, under which Idempotency-Key, and the fingerprint of what it asked for. These three
 * travel together and were three adjacent id and string parameters before.
 */
record IdempotentRequest(Long userId, String key, String fingerprint) {

    IdempotentRequest {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(fingerprint, "fingerprint");
    }

    boolean matches(FinancialTransaction existing) {
        return existing.getRequestHash().equals(fingerprint);
    }
}
