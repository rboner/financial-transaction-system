package com.rboner.finance.account;

import com.rboner.finance.common.event.AuditableEvent;
import com.rboner.finance.common.money.CurrencyCode;
import java.time.Instant;

public record AccountOpened(String accountNumber, long customerId, CurrencyCode currency, long actorUserId,
                            Instant occurredAt) implements AuditableEvent {

    @Override
    public String action() {
        return "ACCOUNT_OPENED";
    }

    @Override
    public String subjectType() {
        return "ACCOUNT";
    }

    @Override
    public String subjectId() {
        return accountNumber;
    }

    @Override
    public String details() {
        return "customer=" + customerId + ", currency=" + currency;
    }
}
