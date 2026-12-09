package com.rboner.finance.transaction;

import static org.assertj.core.api.Assertions.assertThat;

import com.rboner.finance.account.Account;
import com.rboner.finance.account.AccountStatus;
import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.common.money.CurrencyCode;
import com.rboner.finance.config.AppProperties;
import com.rboner.finance.transaction.PostingRules.Rejection;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PostingRulesTest {

    private static final Instant NOW = Instant.parse("2026-12-09T09:00:00Z");
    private static final BigDecimal LIMIT = new BigDecimal("1000.00");

    private final PostingRules rules =
            new PostingRules(new AppProperties(null, new AppProperties.Transactions(LIMIT, null, null, null), null));

    @Test
    void anAmountEqualToTheLimitPassesAndOneCentMoreIsRejected() {
        Account source = funded("2000.00");
        Account target = account("1000000002", CurrencyCode.TRY);

        assertThat(rules.check(LIMIT, source, target)).isEmpty();
        assertThat(codeOf(rules.check(new BigDecimal("1000.01"), source, target)))
                .contains(ErrorCode.AMOUNT_LIMIT_EXCEEDED);
    }

    @Test
    void theWholeBalanceCanBeMovedButNotOneCentMore() {
        Account source = funded("500.00");
        Account target = account("1000000002", CurrencyCode.TRY);

        assertThat(rules.check(new BigDecimal("500.00"), source, target)).isEmpty();
        assertThat(codeOf(rules.check(new BigDecimal("500.01"), source, target)))
                .contains(ErrorCode.INSUFFICIENT_FUNDS);
    }

    @Test
    void aPassiveSourceOrTargetIsRejected() {
        Account passiveSource = funded("500.00");
        passiveSource.changeStatus(AccountStatus.PASSIVE, NOW);
        Account passiveTarget = account("1000000002", CurrencyCode.TRY);
        passiveTarget.changeStatus(AccountStatus.PASSIVE, NOW);
        BigDecimal amount = new BigDecimal("10.00");

        assertThat(codeOf(rules.check(amount, passiveSource, account("1000000003", CurrencyCode.TRY))))
                .contains(ErrorCode.ACCOUNT_INACTIVE);
        assertThat(codeOf(rules.check(amount, funded("500.00"), passiveTarget)))
                .contains(ErrorCode.ACCOUNT_INACTIVE);
    }

    @Test
    void moneyCannotMoveIntoAnAccountOfAnotherCurrency() {
        Account source = funded("500.00");
        Account euroTarget = account("1000000002", CurrencyCode.EUR);

        assertThat(codeOf(rules.check(new BigDecimal("10.00"), source, euroTarget)))
                .contains(ErrorCode.CURRENCY_MISMATCH);
    }

    private static Optional<ErrorCode> codeOf(Optional<Rejection> rejection) {
        return rejection.map(Rejection::code);
    }

    private static Account funded(String balance) {
        Account account = account("1000000001", CurrencyCode.TRY);
        account.deposit(new BigDecimal(balance), NOW);
        return account;
    }

    private static Account account(String accountNumber, CurrencyCode currency) {
        return Account.openForCustomer(accountNumber, 1L, "Main", currency, NOW);
    }
}
