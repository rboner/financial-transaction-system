package com.rboner.finance.audit;

import com.rboner.finance.audit.AuditLog.AuditEntry;
import com.rboner.finance.common.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/audit-log")
@Tag(name = "Audit log")
class AuditController {

    private final AuditLog auditLog;

    AuditController(AuditLog auditLog) {
        this.auditLog = auditLog;
    }

    @GetMapping
    @Operation(summary = "Who changed customers and accounts, newest first (admin)")
    public PageResponse<AuditEntry> list(@RequestParam(required = false) String subjectType,
                                         @RequestParam(required = false) String subjectId,
                                         @RequestParam(defaultValue = "0") int page,
                                         @RequestParam(defaultValue = "50") int size) {
        return auditLog.page(subjectType, subjectId, page, size);
    }
}
