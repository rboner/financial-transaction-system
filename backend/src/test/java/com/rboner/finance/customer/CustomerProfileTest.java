package com.rboner.finance.customer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class CustomerProfileTest {

    @Test
    void normalizesNamesEmailAndPhone() {
        CustomerProfile profile = new CustomerProfile("  Ayşe ", "Yılmaz ", " Ayse@Example.COM ", "   ");

        assertThat(profile.firstName()).isEqualTo("Ayşe");
        assertThat(profile.lastName()).isEqualTo("Yılmaz");
        assertThat(profile.email()).isEqualTo("ayse@example.com");
        assertThat(profile.phone()).isNull();
    }

    @Test
    void rejectsBlankRequiredFields() {
        assertThatThrownBy(() -> new CustomerProfile(" ", "Yılmaz", "a@example.com", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CustomerProfile("Ayşe", "Yılmaz", null, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void doesNotPrintPersonalData() {
        assertThat(new CustomerProfile("Ayşe", "Yılmaz", "a@example.com", "+90 532").toString())
                .doesNotContain("Ayşe").doesNotContain("a@example.com");
    }
}
