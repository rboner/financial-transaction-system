package com.rboner.finance.account;

import com.rboner.finance.common.event.AuditableEvent;
import java.time.Instant;

public record AccountStatusChanged(String accountNumber, AccountStatus from, AccountStatus to, long actorUserId,
                                   Instant occurredAt) implements AuditableEvent {

    @Override
    public String action() {
        return "ACCOUNT_STATUS_CHANGED";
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
        return "from=" + from + ", to=" + to;
    }
}
