package com.rboner.finance.transaction;

import com.rboner.finance.account.Account;
import com.rboner.finance.common.error.ErrorCode;
import com.rboner.finance.config.AppProperties;
import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
class PostingRules {

    private final BigDecimal maxAmount;

    PostingRules(AppProperties properties) {
        this.maxAmount = properties.transactions().maxAmount();
    }

    Optional<Rejection> check(BigDecimal amount, Account source, Account target) {
        if (amount.compareTo(maxAmount) > 0) {
            return Rejection.of(ErrorCode.AMOUNT_LIMIT_EXCEEDED,
                    "Amount " + amount + " exceeds the limit of " + maxAmount);
        }
        if (!source.isActive()) {
            return Rejection.of(ErrorCode.ACCOUNT_INACTIVE, "Account " + source.getAccountNumber() + " is not active");
        }
        if (!target.isActive()) {
            return Rejection.of(ErrorCode.ACCOUNT_INACTIVE, "Account " + target.getAccountNumber() + " is not active");
        }
        if (source.getCurrency() != target.getCurrency()) {
            return Rejection.of(ErrorCode.CURRENCY_MISMATCH,
                    "Cannot move " + source.getCurrency() + " into a " + target.getCurrency() + " account");
        }
        if (!source.isSystem() && !source.canCover(amount)) {
            return Rejection.of(ErrorCode.INSUFFICIENT_FUNDS,
                    "Account " + source.getAccountNumber() + " balance is not sufficient for " + amount);
        }
        return Optional.empty();
    }

    record Rejection(ErrorCode code, String reason) {

        static Optional<Rejection> of(ErrorCode code, String reason) {
            return Optional.of(new Rejection(code, reason));
        }
    }
}
