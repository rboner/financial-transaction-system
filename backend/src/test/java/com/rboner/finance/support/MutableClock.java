package com.rboner.finance.support;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Lets a test place transactions on chosen dates. Database triggers forbid rewriting created_at afterwards, so
 * the only honest way to build dated history is to create it while the clock points at that date.
 */
public class MutableClock extends Clock {

    private volatile Instant fixed;

    public void set(String isoOffsetDateTime) {
        fixed = OffsetDateTime.parse(isoOffsetDateTime).toInstant();
    }

    public void reset() {
        fixed = null;
    }

    @Override
    public Instant instant() {
        Instant current = fixed;
        return current != null ? current : Instant.now();
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        MutableClock parent = this;
        return new Clock() {
            @Override
            public ZoneId getZone() {
                return zone;
            }

            @Override
            public Clock withZone(ZoneId other) {
                return parent.withZone(other);
            }

            @Override
            public Instant instant() {
                return parent.instant();
            }
        };
    }
}
