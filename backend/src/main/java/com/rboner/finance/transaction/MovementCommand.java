package com.rboner.finance.transaction;

import java.math.BigDecimal;

/**
 * A validated, fully resolved request to move money from one account to another. Deposits come from and
 * withdrawals go to the system cash account of the currency, so all three types share one posting path.
 * Create instances through the named factories: two adjacent account ids are easy to swap in a constructor call.
 */
record MovementCommand(TransactionType type, Long sourceAccountId, Long targetAccountId, BigDecimal amount,
                       String description) {

    static MovementCommand deposit(Long cashAccountId, Long accountId, BigDecimal amount, String description) {
        return new MovementCommand(TransactionType.DEPOSIT, cashAccountId, accountId, amount, description);
    }

    static MovementCommand withdrawal(Long accountId, Long cashAccountId, BigDecimal amount, String description) {
        return new MovementCommand(TransactionType.WITHDRAWAL, accountId, cashAccountId, amount, description);
    }

    static MovementCommand transfer(Long fromAccountId, Long toAccountId, BigDecimal amount, String description) {
        return new MovementCommand(TransactionType.TRANSFER, fromAccountId, toAccountId, amount, description);
    }
}
