package com.rboner.finance.transaction;

import static org.assertj.core.api.Assertions.assertThat;

import com.rboner.finance.common.money.CurrencyCode;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class RequestFingerprintTest {

    @Test
    void theSameAmountWrittenDifferentlyHasTheSameFingerprint() {
        assertThat(RequestFingerprint.of(transfer("10")))
                .isEqualTo(RequestFingerprint.of(transfer("10.00")));
    }

    @Test
    void anyChangeToTheRequestChangesTheFingerprint() {
        String original = RequestFingerprint.of(transfer("10.00"));

        assertThat(RequestFingerprint.of(transfer("10.01"))).isNotEqualTo(original);
        assertThat(RequestFingerprint.of(new MovementCommand(TransactionType.DEPOSIT, 1L, 2L,
                CurrencyCode.TRY, new BigDecimal("10.00"), "rent"))).isNotEqualTo(original);
        assertThat(RequestFingerprint.of(new MovementCommand(TransactionType.TRANSFER, 3L, 2L,
                CurrencyCode.TRY, new BigDecimal("10.00"), "rent"))).isNotEqualTo(original);
        assertThat(RequestFingerprint.of(new MovementCommand(TransactionType.TRANSFER, 1L, 3L,
                CurrencyCode.TRY, new BigDecimal("10.00"), "rent"))).isNotEqualTo(original);
        assertThat(RequestFingerprint.of(new MovementCommand(TransactionType.TRANSFER, 1L, 2L,
                CurrencyCode.TRY, new BigDecimal("10.00"), "other"))).isNotEqualTo(original);
    }

    private static MovementCommand transfer(String amount) {
        return new MovementCommand(TransactionType.TRANSFER, 1L, 2L, CurrencyCode.TRY, new BigDecimal(amount), "rent");
    }
}
