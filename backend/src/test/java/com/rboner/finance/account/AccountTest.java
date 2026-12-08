package com.rboner.finance.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rboner.finance.account.AccountDtos.AccountLookupResponse;
import com.rboner.finance.common.money.CurrencyCode;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class AccountTest {

    private static final Instant NOW = Instant.parse("2026-12-09T09:00:00Z");

    @Test
    void aCustomerAccountCannotBeWithdrawnBelowZero() {
        Account account = Account.openForCustomer("1000000001", 1L, "Main", CurrencyCode.TRY, NOW);
        account.deposit(new BigDecimal("50.00"), NOW);

        assertThatThrownBy(() -> account.withdraw(new BigDecimal("50.01"), NOW))
                .isInstanceOf(IllegalStateException.class);
        account.withdraw(new BigDecimal("50.00"), NOW);
        assertThat(account.getBalance()).isEqualByComparingTo("0");
    }

    @Test
    void depositsAndWithdrawalsRejectNonPositiveAmounts() {
        Account account = Account.openForCustomer("1000000001", 1L, "Main", CurrencyCode.TRY, NOW);

        assertThatThrownBy(() -> account.deposit(new BigDecimal("-5.00"), NOW)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> account.deposit(BigDecimal.ZERO, NOW)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> account.withdraw(new BigDecimal("-5.00"), NOW)).isInstanceOf(IllegalArgumentException.class);
        assertThat(account.getBalance()).isEqualByComparingTo("0");
    }

    @Test
    void newAccountsAreActiveWithAZeroBalance() {
        Account account = Account.openForCustomer("1000000001", 1L, "Main", CurrencyCode.EUR, NOW);

        assertThat(account.isActive()).isTrue();
        assertThat(account.isSystem()).isFalse();
        assertThat(account.getBalance()).isEqualByComparingTo("0");
    }

    @Test
    void ownerNamesAreMaskedWordByWord() {
        assertThat(AccountLookupResponse.mask("Ayşe Yılmaz")).isEqualTo("Ay** Yı****");
        assertThat(AccountLookupResponse.mask("Ali  Can")).isEqualTo("Al* Ca*");
        assertThat(AccountLookupResponse.mask("Bo")).isEqualTo("B*");
    }
}
