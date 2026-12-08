package com.rboner.finance.transaction;

import java.math.BigDecimal;

/**
 * A validated, fully resolved request to move money from one account to another. Deposits come from and
 * withdrawals go to the system cash account of the currency, so all three types share one posting path.
 */
record MovementCommand(TransactionType type, Long sourceAccountId, Long targetAccountId, BigDecimal amount,
                       String description) {
}
