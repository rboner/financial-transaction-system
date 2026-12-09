package com.rboner.finance.customer;

import com.rboner.finance.common.event.AuditableEvent;
import java.time.Instant;

public record CustomerRegistered(long customerId, long actorUserId, Instant occurredAt) implements AuditableEvent {

    @Override
    public String action() {
        return "CUSTOMER_REGISTERED";
    }

    @Override
    public String subjectType() {
        return "CUSTOMER";
    }

    @Override
    public String subjectId() {
        return Long.toString(customerId);
    }

    @Override
    public String details() {
        return null;
    }
}
