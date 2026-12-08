package com.rboner.finance.transaction;

/**
 * Deposits take money from the currency's cash account and withdrawals return it there; transfers stay between
 * customer accounts. The posting logic asks the type which side is the cash account instead of comparing constants.
 */
public enum TransactionType {
    DEPOSIT(true, false),
    WITHDRAWAL(false, true),
    TRANSFER(false, false);

    private final boolean sourceIsCash;
    private final boolean targetIsCash;

    TransactionType(boolean sourceIsCash, boolean targetIsCash) {
        this.sourceIsCash = sourceIsCash;
        this.targetIsCash = targetIsCash;
    }

    boolean sourceIsCash() {
        return sourceIsCash;
    }

    boolean targetIsCash() {
        return targetIsCash;
    }
}
