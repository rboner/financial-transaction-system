package com.rboner.finance.audit;

import com.rboner.finance.common.event.AuditableEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Writes the audit entry inside the transaction that made the change, just before it commits: the change and its
 * audit record commit together, and a rolled-back change leaves no audit record behind.
 */
@Component
class AuditListener {

    private final AuditLog auditLog;

    AuditListener(AuditLog auditLog) {
        this.auditLog = auditLog;
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void record(AuditableEvent event) {
        auditLog.append(event);
    }
}
