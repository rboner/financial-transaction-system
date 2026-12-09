package com.rboner.finance.audit;

import com.rboner.finance.common.event.AuditableEvent;
import com.rboner.finance.common.web.PageRequests;
import com.rboner.finance.common.web.PageResponse;
import com.rboner.finance.common.web.RequestIdFilter;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.slf4j.MDC;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** Append-only store of audited actions; a trigger rejects updates and deletes. */
@Repository
class AuditLog {

    private final JdbcClient jdbc;

    AuditLog(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    void append(AuditableEvent event) {
        jdbc.sql("""
                        insert into audit_log (occurred_at, actor_user_id, action, subject_type, subject_id, details,
                                               request_id)
                        values (:occurredAt, :actor, :action, :subjectType, :subjectId, :details, :requestId)
                        """)
                .param("occurredAt", Timestamp.from(event.occurredAt()))
                .param("actor", event.actorUserId())
                .param("action", event.action())
                .param("subjectType", event.subjectType())
                .param("subjectId", event.subjectId())
                .param("details", event.details())
                .param("requestId", MDC.get(RequestIdFilter.MDC_KEY))
                .update();
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    PageResponse<AuditEntry> page(String subjectType, String subjectId, int page, int size) {
        Pageable pageable = PageRequests.of(page, size);
        String filter = """
                where (:subjectType = '' or a.subject_type = :subjectType)
                  and (:subjectId = '' or a.subject_id = :subjectId)
                """;
        String type = StringUtils.hasText(subjectType) ? subjectType.trim() : "";
        String id = StringUtils.hasText(subjectId) ? subjectId.trim() : "";
        long total = jdbc.sql("select count(*) from audit_log a " + filter)
                .param("subjectType", type).param("subjectId", id)
                .query(Long.class).single();
        List<AuditEntry> rows = jdbc.sql("""
                        select a.id, a.occurred_at, a.actor_user_id, u.username, a.action, a.subject_type,
                               a.subject_id, a.details, a.request_id
                        from audit_log a join app_users u on u.id = a.actor_user_id
                        """ + filter + """
                        order by a.occurred_at desc, a.id desc
                        limit :limit offset :offset
                        """)
                .param("subjectType", type).param("subjectId", id)
                .param("limit", pageable.getPageSize()).param("offset", pageable.getOffset())
                .query((rs, row) -> new AuditEntry(rs.getLong("id"), rs.getTimestamp("occurred_at").toInstant(),
                        rs.getLong("actor_user_id"), rs.getString("username"), rs.getString("action"),
                        rs.getString("subject_type"), rs.getString("subject_id"), rs.getString("details"),
                        rs.getString("request_id")))
                .list();
        return PageResponse.of(new PageImpl<>(rows, pageable, total), entry -> entry);
    }

    record AuditEntry(long id, Instant occurredAt, long actorUserId, String actorUsername, String action,
                      String subjectType, String subjectId, String details, String requestId) {
    }
}
