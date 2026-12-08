CREATE FUNCTION reject_history_change() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION '% on % is not allowed: financial history is append-only', TG_OP, TG_TABLE_NAME
        USING ERRCODE = 'restrict_violation';
END;
$$;

CREATE TRIGGER trg_ledger_entries_append_only
    BEFORE UPDATE OR DELETE
    ON ledger_entries
    FOR EACH ROW
EXECUTE FUNCTION reject_history_change();

CREATE TRIGGER trg_ledger_entries_no_truncate
    BEFORE TRUNCATE
    ON ledger_entries
    FOR EACH STATEMENT
EXECUTE FUNCTION reject_history_change();

CREATE TRIGGER trg_transactions_no_delete
    BEFORE DELETE
    ON transactions
    FOR EACH ROW
EXECUTE FUNCTION reject_history_change();

CREATE TRIGGER trg_transactions_no_truncate
    BEFORE TRUNCATE
    ON transactions
    FOR EACH STATEMENT
EXECUTE FUNCTION reject_history_change();

CREATE TRIGGER trg_accounts_no_delete
    BEFORE DELETE
    ON accounts
    FOR EACH ROW
EXECUTE FUNCTION reject_history_change();

CREATE FUNCTION guard_transaction_update() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    IF OLD.status <> 'PENDING' THEN
        RAISE EXCEPTION 'transaction % is already final (%)', OLD.reference_no, OLD.status
            USING ERRCODE = 'restrict_violation';
    END IF;

    IF (NEW.id, NEW.reference_no, NEW.type, NEW.amount, NEW.currency, NEW.source_account_id,
        NEW.target_account_id, NEW.description, NEW.idempotency_key, NEW.request_hash,
        NEW.initiated_by, NEW.created_at)
        IS DISTINCT FROM
       (OLD.id, OLD.reference_no, OLD.type, OLD.amount, OLD.currency, OLD.source_account_id,
        OLD.target_account_id, OLD.description, OLD.idempotency_key, OLD.request_hash,
        OLD.initiated_by, OLD.created_at) THEN
        RAISE EXCEPTION 'only the outcome of transaction % may change', OLD.reference_no
            USING ERRCODE = 'restrict_violation';
    END IF;

    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_transactions_outcome_only
    BEFORE UPDATE
    ON transactions
    FOR EACH ROW
EXECUTE FUNCTION guard_transaction_update();
