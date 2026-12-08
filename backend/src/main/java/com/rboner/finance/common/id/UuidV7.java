package com.rboner.finance.common.id;

import java.security.SecureRandom;
import java.util.UUID;

/**
 * Time-ordered UUID (RFC 9562 version 7). New keys land at the end of the primary key index,
 * so inserts stay sequential instead of scattering across B-tree pages like random UUIDs.
 */
public final class UuidV7 {

    private static final SecureRandom RANDOM = new SecureRandom();

    private UuidV7() {
    }

    public static UUID generate() {
        long timestamp = System.currentTimeMillis();
        long mostSignificant = (timestamp << 16) | (0x7L << 12) | (RANDOM.nextInt() & 0x0FFF);
        long leastSignificant = (RANDOM.nextLong() & 0x3FFFFFFFFFFFFFFFL) | 0x8000000000000000L;
        return new UUID(mostSignificant, leastSignificant);
    }
}
