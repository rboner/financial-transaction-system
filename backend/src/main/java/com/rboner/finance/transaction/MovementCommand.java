package com.rboner.finance.transaction;

import com.rboner.finance.account.Account;
import com.rboner.finance.common.money.CurrencyCode;
import java.math.BigDecimal;

/**
 * A validated, fully resolved request to move money from one account to another. Deposits come from and
 * withdrawals go to the system cash account of the currency, so all three types share one posting path. The
 * factories take the accounts themselves, so ids cannot be swapped and the currency comes from the source.
 */
record MovementCommand(TransactionType type, long sourceAccountId, long targetAccountId, CurrencyCode currency,
                       BigDecimal amount, String description) {

    static MovementCommand deposit(Account cash, Account account, BigDecimal amount, String description) {
        return between(TransactionType.DEPOSIT, cash, account, amount, description);
    }

    static MovementCommand withdrawal(Account account, Account cash, BigDecimal amount, String description) {
        return between(TransactionType.WITHDRAWAL, account, cash, amount, description);
    }

    static MovementCommand transfer(Account from, Account to, BigDecimal amount, String description) {
        return between(TransactionType.TRANSFER, from, to, amount, description);
    }

    private static MovementCommand between(TransactionType type, Account source, Account target, BigDecimal amount,
                                           String description) {
        return new MovementCommand(type, source.getId(), target.getId(), source.getCurrency(), amount, description);
    }
}
