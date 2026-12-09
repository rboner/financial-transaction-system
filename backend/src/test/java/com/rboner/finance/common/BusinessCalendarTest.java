package com.rboner.finance.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.rboner.finance.common.time.BusinessCalendar;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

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

    private static BusinessCalendar calendarAt(String instant) {
        return new BusinessCalendar(Clock.fixed(Instant.parse(instant), ZoneOffset.UTC), ISTANBUL);
    }
}
