package com.rboner.finance.transaction;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;

/**
 * Hash of what a money request asks for. A retried request must match the stored hash; the same
 * Idempotency-Key with a different body is a client bug and is rejected instead of being replayed.
 */
final class RequestFingerprint {

    private RequestFingerprint() {
    }

    static String of(MovementCommand command) {
        String canonical = String.join("|",
                command.type().name(),
                String.valueOf(command.sourceAccountId()),
                String.valueOf(command.targetAccountId()),
                command.amount().stripTrailingZeros().toPlainString(),
                Objects.toString(command.description(), ""));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
