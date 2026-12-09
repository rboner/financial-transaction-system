CREATE TABLE audit_log
(
    id            BIGSERIAL PRIMARY KEY,
    occurred_at   TIMESTAMPTZ NOT NULL,
    actor_user_id BIGINT      NOT NULL REFERENCES app_users (id),
    action        VARCHAR(50) NOT NULL,
    subject_type  VARCHAR(30) NOT NULL,
    subject_id    VARCHAR(64) NOT NULL,
    details       VARCHAR(500),
    request_id    VARCHAR(64)
);

CREATE INDEX ix_audit_log_occurred_at ON audit_log (occurred_at DESC, id DESC);
CREATE INDEX ix_audit_log_subject ON audit_log (subject_type, subject_id, occurred_at DESC);

CREATE TRIGGER trg_audit_log_append_only
    BEFORE UPDATE OR DELETE
    ON audit_log
    FOR EACH ROW
EXECUTE FUNCTION reject_history_change();

CREATE TRIGGER trg_audit_log_no_truncate
    BEFORE TRUNCATE
    ON audit_log
    FOR EACH STATEMENT
EXECUTE FUNCTION reject_history_change();
