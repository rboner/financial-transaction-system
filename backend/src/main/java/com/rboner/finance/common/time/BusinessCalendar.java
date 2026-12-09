package com.rboner.finance.common.time;

import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.common.error.ErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;

/**
 * Calendar days in the institution's time zone. History filters, reports and reference numbers all take their day
 * boundaries from here, so a date such as 2026-12-09 covers the same instants everywhere.
 */
public final class BusinessCalendar {

    private static final LocalDate FIRST_SUPPORTED_DAY = LocalDate.of(1900, 1, 1);
    private static final LocalDate LAST_SUPPORTED_DAY = LocalDate.of(9999, 12, 31);
    private static final String OUT_OF_RANGE = "dates must be between " + FIRST_SUPPORTED_DAY + " and "
            + LAST_SUPPORTED_DAY;

    private final Clock clock;
    private final ZoneId zone;
    private final Instant firstSupportedInstant;
    private final Instant endOfSupportedInstants;

    public BusinessCalendar(Clock clock, ZoneId zone) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.zone = Objects.requireNonNull(zone, "zone");
        this.firstSupportedInstant = FIRST_SUPPORTED_DAY.atStartOfDay(zone).toInstant();
        this.endOfSupportedInstants = LAST_SUPPORTED_DAY.plusDays(1).atStartOfDay(zone).toInstant();
    }

    public LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), zone);
    }

    public Instant startOf(LocalDate day) {
        return requireSupported(day).atStartOfDay(zone).toInstant();
    }

    public Instant endExclusive(LocalDate day) {
        return requireSupported(day).plusDays(1).atStartOfDay(zone).toInstant();
    }

    public LocalDate requireSupported(LocalDate day) {
        if (day.isBefore(FIRST_SUPPORTED_DAY) || day.isAfter(LAST_SUPPORTED_DAY)) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, OUT_OF_RANGE);
        }
        return day;
    }

    public Instant requireSupported(Instant instant) {
        if (instant.isBefore(firstSupportedInstant) || !instant.isBefore(endOfSupportedInstants)) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, OUT_OF_RANGE);
        }
        return instant;
    }

    public ZoneId zone() {
        return zone;
    }
}
