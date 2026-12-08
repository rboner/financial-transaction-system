package com.rboner.finance.transaction;

/**
 * Deposits take money from the currency's cash account and withdrawals return it there; transfers stay between
 * customer accounts. The posting logic asks the type which side is the cash account instead of comparing constants.
 */
public enum TransactionType {
    DEPOSIT(CashSide.SOURCE),
    WITHDRAWAL(CashSide.TARGET),
    TRANSFER(CashSide.NONE);

    private enum CashSide { SOURCE, TARGET, NONE }

    private final CashSide cashSide;

    TransactionType(CashSide cashSide) {
        this.cashSide = cashSide;
    }

    boolean sourceIsCash() {
        return cashSide == CashSide.SOURCE;
    }

    boolean targetIsCash() {
        return cashSide == CashSide.TARGET;
    }
}
