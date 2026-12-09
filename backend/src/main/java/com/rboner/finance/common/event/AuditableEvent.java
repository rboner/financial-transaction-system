package com.rboner.finance.common.event;

import java.time.Instant;

/**
 * A domain event that belongs in the audit log: who did what to which record, and when. Modules publish these
 * without knowing who records them, and the audit module records them without knowing the modules.
 */
public interface AuditableEvent {

    long actorUserId();

    Instant occurredAt();

    String action();

    String subjectType();

    String subjectId();

    /** A short, non-personal description of the change, or null. */
    String details();
}
