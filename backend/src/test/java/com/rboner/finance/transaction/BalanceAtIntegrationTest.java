package com.rboner.finance.transaction;

import static org.assertj.core.api.Assertions.assertThat;

import com.rboner.finance.account.AccountDtos.AccountResponse;
import com.rboner.finance.account.AccountRepository;
import com.rboner.finance.account.AccountType;
import com.rboner.finance.common.money.CurrencyCode;
import com.rboner.finance.security.CurrentUser;
import com.rboner.finance.support.IntegrationTest;
import com.rboner.finance.support.TestData;
import com.rboner.finance.support.TestData.CustomerWithLogin;
import com.rboner.finance.transaction.TransactionDtos.DepositRequest;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BalanceAtIntegrationTest extends IntegrationTest {

    private static final String POSTED_AT = "2018-06-11T09:15:00+03:00";

    @Autowired
    MoneyMovementService money;

    @Autowired
    TransactionQueryService queries;

    @Autowired
    AccountRepository accounts;

    @Test
    void aPostingMadeExactlyAtTheRequestedMomentCounts() {
        CustomerWithLogin owner = data.customer();
        AccountResponse account = data.account(owner, CurrencyCode.TRY);
        Long cash = accounts.findByTypeAndCurrency(AccountType.SYSTEM, CurrencyCode.TRY).orElseThrow().getId();
        clock.set(POSTED_AT);
        Instant postedAt = clock.instant();
        Instant justBefore = postedAt.minus(1, ChronoUnit.MICROS);

        money.deposit(owner.user(), TestData.key(), new DepositRequest(account.id(), new BigDecimal("100.00"), null));

        assertThat(balanceAt(owner.user(), account.id(), justBefore)).isEqualByComparingTo("0.00");
        assertThat(balanceAt(owner.user(), account.id(), postedAt)).isEqualByComparingTo("100.00");
        assertThat(balanceAt(owner.user(), account.id(), postedAt.plusSeconds(1))).isEqualByComparingTo("100.00");
        CurrentUser admin = data.admin();
        assertThat(balanceAt(admin, cash, postedAt).subtract(balanceAt(admin, cash, justBefore)))
                .isEqualByComparingTo("-100.00");
    }

    @Test
    void aCashAccountWithNoEntriesYetHasATwoDecimalZeroBalance() {
        Long cash = accounts.findByTypeAndCurrency(AccountType.SYSTEM, CurrencyCode.TRY).orElseThrow().getId();

        BigDecimal balance = balanceAt(data.admin(), cash, Instant.parse("1990-01-01T00:00:00Z"));

        assertThat(balance).isEqualTo(new BigDecimal("0.00"));
    }

    private BigDecimal balanceAt(CurrentUser user, Long accountId, Instant at) {
        return queries.balanceAt(user, accountId, at).balance();
    }
}
