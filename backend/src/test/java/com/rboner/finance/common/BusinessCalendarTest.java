package com.rboner.finance.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rboner.finance.common.error.ApiException;
import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.common.time.BusinessCalendar;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BusinessCalendarTest {

    private static final ZoneId ISTANBUL = ZoneId.of("Europe/Istanbul");

    @Test
    void todayRollsOverAtIstanbulMidnightNotUtcMidnight() {
        assertThat(calendarAt("2026-12-09T20:59:59Z").today()).isEqualTo(LocalDate.parse("2026-12-09"));
        assertThat(calendarAt("2026-12-09T21:00:00Z").today()).isEqualTo(LocalDate.parse("2026-12-10"));
    }

    @Test
    void aDayRunsFromIstanbulMidnightToTheNextIstanbulMidnight() {
        BusinessCalendar calendar = calendarAt("2026-12-09T12:00:00Z");
        LocalDate day = LocalDate.parse("2026-12-09");

        assertThat(calendar.startOf(day)).isEqualTo(Instant.parse("2026-12-08T21:00:00Z"));
        assertThat(calendar.endExclusive(day)).isEqualTo(Instant.parse("2026-12-09T21:00:00Z"));
    }

    @Test
    void daysFrom1900To9999AreSupported() {
        BusinessCalendar calendar = calendarAt("2026-12-09T12:00:00Z");

        assertThat(calendar.startOf(LocalDate.parse("1900-01-01"))).isNotNull();
        assertThat(calendar.endExclusive(LocalDate.parse("9999-12-31"))).isNotNull();
        assertThat(calendar.requireSupported(calendar.endExclusive(LocalDate.parse("9999-12-31")).minusNanos(1)))
                .isNotNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"1899-12-31", "+10000-01-01", "-999999999-01-01", "+999999999-12-31"})
    void daysOutsideTheSupportedRangeAreRejectedAsValidationErrors(String day) {
        BusinessCalendar calendar = calendarAt("2026-12-09T12:00:00Z");
        LocalDate date = LocalDate.parse(day);

        assertRejected(() -> calendar.startOf(date));
        assertRejected(() -> calendar.endExclusive(date));
    }

    @Test
    void instantsOutsideTheSupportedDaysAreRejectedAsValidationErrors() {
        BusinessCalendar calendar = calendarAt("2026-12-09T12:00:00Z");

        assertRejected(() -> calendar.requireSupported(calendar.startOf(LocalDate.parse("1900-01-01")).minusNanos(1)));
        assertRejected(() -> calendar.requireSupported(calendar.endExclusive(LocalDate.parse("9999-12-31"))));
        assertRejected(() -> calendar.requireSupported(Instant.MAX));
    }

    private static void assertRejected(Runnable call) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.code()).isEqualTo(ErrorCode.VALIDATION_FAILED));
    }

    private static BusinessCalendar calendarAt(String instant) {
        return new BusinessCalendar(Clock.fixed(Instant.parse(instant), ZoneOffset.UTC), ISTANBUL);
    }
}
