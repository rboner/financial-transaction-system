package com.rboner.finance.transaction;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rboner.finance.common.error.ApiException;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class TransactionSearchCriteriaTest {

    private static final Instant MONDAY = Instant.parse("2026-12-07T00:00:00Z");
    private static final Instant TUESDAY = Instant.parse("2026-12-08T00:00:00Z");

    @Test
    void rejectsAnEmptyOrReversedDateRange() {
        assertThatThrownBy(() -> criteria(TUESDAY, MONDAY, null, null)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> criteria(MONDAY, MONDAY, null, null)).isInstanceOf(ApiException.class);
    }

    @Test
    void rejectsAMinimumAboveTheMaximum() {
        assertThatThrownBy(() -> criteria(null, null, new BigDecimal("20"), new BigDecimal("10")))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void acceptsOpenEndedFilters() {
        assertThatCode(() -> criteria(MONDAY, null, new BigDecimal("10"), null)).doesNotThrowAnyException();
        assertThatCode(() -> criteria(MONDAY, TUESDAY, new BigDecimal("10"), new BigDecimal("10")))
                .doesNotThrowAnyException();
    }

    private static TransactionSearchCriteria criteria(Instant from, Instant to, BigDecimal min, BigDecimal max) {
        return new TransactionSearchCriteria(null, from, to, null, null, min, max);
    }
}
