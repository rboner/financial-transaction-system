package com.rboner.finance.customer;

import com.rboner.finance.common.event.AuditableEvent;
import java.time.Instant;

/** Records that the profile changed, not the old or new contact details, which are personal data. */
public record CustomerProfileUpdated(long customerId, long actorUserId, Instant occurredAt) implements AuditableEvent {

    @Override
    public String action() {
        return "CUSTOMER_PROFILE_UPDATED";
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
