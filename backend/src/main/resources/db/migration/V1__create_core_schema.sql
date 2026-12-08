CREATE TABLE customers
(
    id         BIGSERIAL PRIMARY KEY,
    first_name VARCHAR(100) NOT NULL,
    last_name  VARCHAR(100) NOT NULL,
    email      VARCHAR(255) NOT NULL,
    phone      VARCHAR(30),
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version    BIGINT       NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX ux_customers_email ON customers (lower(email));
CREATE INDEX ix_customers_created_at ON customers (created_at DESC, id DESC);

CREATE TABLE app_users
(
    id            BIGSERIAL PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL CHECK (role IN ('ADMIN', 'CUSTOMER')),
    customer_id   BIGINT UNIQUE REFERENCES customers (id),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_app_users_customer_link CHECK ((role = 'CUSTOMER') = (customer_id IS NOT NULL))
);

CREATE UNIQUE INDEX ux_app_users_username ON app_users (lower(username));

CREATE SEQUENCE account_number_seq START WITH 1000000001;

CREATE TABLE accounts
(
    id             BIGSERIAL PRIMARY KEY,
    account_number VARCHAR(20)    NOT NULL UNIQUE,
    customer_id    BIGINT REFERENCES customers (id),
    type           VARCHAR(20)    NOT NULL CHECK (type IN ('CUSTOMER', 'SYSTEM')),
    name           VARCHAR(100)   NOT NULL,
    currency       CHAR(3)        NOT NULL CHECK (currency IN ('TRY', 'USD', 'EUR')),
    balance        NUMERIC(19, 2) NOT NULL DEFAULT 0,
    status         VARCHAR(20)    NOT NULL CHECK (status IN ('ACTIVE', 'PASSIVE')),
    created_at     TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ    NOT NULL DEFAULT now(),
    version        BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT ck_accounts_owner CHECK ((type = 'CUSTOMER') = (customer_id IS NOT NULL)),
    CONSTRAINT ck_accounts_customer_balance_non_negative CHECK (type = 'SYSTEM' OR balance >= 0)
);

CREATE INDEX ix_accounts_customer ON accounts (customer_id);
CREATE UNIQUE INDEX ux_accounts_one_system_account_per_currency ON accounts (currency) WHERE type = 'SYSTEM';

CREATE SEQUENCE transaction_reference_seq;

CREATE TABLE transactions
(
    id                UUID PRIMARY KEY,
    reference_no      VARCHAR(30)    NOT NULL UNIQUE,
    type              VARCHAR(20)    NOT NULL CHECK (type IN ('DEPOSIT', 'WITHDRAWAL', 'TRANSFER')),
    status            VARCHAR(20)    NOT NULL CHECK (status IN ('PENDING', 'SUCCESS', 'FAILED')),
    amount            NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    currency          CHAR(3)        NOT NULL,
    source_account_id BIGINT         NOT NULL REFERENCES accounts (id),
    target_account_id BIGINT         NOT NULL REFERENCES accounts (id),
    description       VARCHAR(255),
    failure_code      VARCHAR(50),
    failure_reason    VARCHAR(255),
    idempotency_key   VARCHAR(100)   NOT NULL,
    request_hash      CHAR(64)       NOT NULL,
    initiated_by      BIGINT         NOT NULL REFERENCES app_users (id),
    created_at        TIMESTAMPTZ    NOT NULL,
    completed_at      TIMESTAMPTZ,
    CONSTRAINT ck_transactions_distinct_accounts CHECK (source_account_id <> target_account_id),
    CONSTRAINT ck_transactions_completion CHECK ((status = 'PENDING') = (completed_at IS NULL)),
    CONSTRAINT ck_transactions_failure CHECK ((status = 'FAILED') = (failure_code IS NOT NULL)),
    CONSTRAINT ux_transactions_idempotency UNIQUE (initiated_by, idempotency_key)
);

CREATE INDEX ix_transactions_source_created ON transactions (source_account_id, created_at DESC);
CREATE INDEX ix_transactions_target_created ON transactions (target_account_id, created_at DESC);
CREATE INDEX ix_transactions_created_at ON transactions (created_at);
CREATE INDEX ix_transactions_pending ON transactions (created_at) WHERE status = 'PENDING';

CREATE TABLE ledger_entries
(
    id             BIGSERIAL PRIMARY KEY,
    transaction_id UUID           NOT NULL REFERENCES transactions (id),
    account_id     BIGINT         NOT NULL REFERENCES accounts (id),
    direction      VARCHAR(6)     NOT NULL CHECK (direction IN ('DEBIT', 'CREDIT')),
    amount         NUMERIC(19, 2) NOT NULL,
    balance_after  NUMERIC(19, 2),
    created_at     TIMESTAMPTZ    NOT NULL,
    CONSTRAINT ck_ledger_entries_signed_amount CHECK (
        (direction = 'DEBIT' AND amount < 0) OR (direction = 'CREDIT' AND amount > 0)),
    CONSTRAINT ux_ledger_entries_transaction_account UNIQUE (transaction_id, account_id)
);

CREATE INDEX ix_ledger_entries_account_created ON ledger_entries (account_id, created_at, id);

COMMENT ON COLUMN ledger_entries.amount IS 'Signed amount: negative for DEBIT (money leaves the account), positive for CREDIT.';
COMMENT ON COLUMN ledger_entries.balance_after IS 'Running balance of a customer account after this entry. NULL for system accounts, whose balance is derived from the ledger.';
