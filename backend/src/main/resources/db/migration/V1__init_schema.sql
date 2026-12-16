-- LedgerCore Initial PostgreSQL Schema
-- Enforces double-entry ledger invariants, idempotency, and auditability

CREATE TABLE accounts (
    id              UUID PRIMARY KEY,
    account_number  VARCHAR(32) NOT NULL UNIQUE,
    holder_name     VARCHAR(160) NOT NULL,
    email           VARCHAR(160),
    account_type    VARCHAR(32) NOT NULL CHECK (account_type IN ('CUSTOMER', 'BUSINESS', 'SYSTEM_CLEARING', 'SYSTEM_FEE')),
    currency        VARCHAR(3) NOT NULL DEFAULT 'INR',
    balance         NUMERIC(19, 4) NOT NULL DEFAULT 0.0000,
    allow_negative  BOOLEAN NOT NULL DEFAULT FALSE,
    status          VARCHAR(24) NOT NULL CHECK (status IN ('ACTIVE', 'FROZEN', 'CLOSED')),
    version         BIGINT NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_balance_non_negative CHECK (allow_negative = TRUE OR balance >= 0)
);

CREATE INDEX idx_accounts_status ON accounts(status);
CREATE INDEX idx_accounts_type ON accounts(account_type);
CREATE INDEX idx_accounts_holder ON accounts(LOWER(holder_name));

CREATE TABLE transactions (
    id                      UUID PRIMARY KEY,
    reference               VARCHAR(48) NOT NULL UNIQUE,
    idempotency_key         VARCHAR(128) NOT NULL UNIQUE,
    type                    VARCHAR(24) NOT NULL CHECK (type IN ('DEPOSIT', 'WITHDRAWAL', 'TRANSFER', 'REVERSAL', 'REFUND')),
    status                  VARCHAR(24) NOT NULL CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED', 'REVERSED')),
    amount                  NUMERIC(19, 4) NOT NULL CHECK (amount > 0),
    currency                VARCHAR(3) NOT NULL DEFAULT 'INR',
    source_account_id       UUID REFERENCES accounts(id),
    destination_account_id  UUID REFERENCES accounts(id),
    related_transaction_id  UUID REFERENCES transactions(id),
    description             VARCHAR(255),
    failure_reason          VARCHAR(255),
    created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    completed_at            TIMESTAMPTZ
);

CREATE INDEX idx_transactions_created_at ON transactions(created_at DESC);
CREATE INDEX idx_transactions_status ON transactions(status);
CREATE INDEX idx_transactions_type ON transactions(type);
CREATE INDEX idx_transactions_source ON transactions(source_account_id);
CREATE INDEX idx_transactions_dest ON transactions(destination_account_id);

CREATE TABLE ledger_entries (
    id              UUID PRIMARY KEY,
    transaction_id  UUID NOT NULL REFERENCES transactions(id),
    account_id      UUID NOT NULL REFERENCES accounts(id),
    entry_type      VARCHAR(12) NOT NULL CHECK (entry_type IN ('DEBIT', 'CREDIT')),
    amount          NUMERIC(19, 4) NOT NULL CHECK (amount > 0),
    balance_after   NUMERIC(19, 4) NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_ledger_entries_tx ON ledger_entries(transaction_id);
CREATE INDEX idx_ledger_entries_account ON ledger_entries(account_id, created_at DESC);

CREATE TABLE reconciliation_batches (
    id                  UUID PRIMARY KEY,
    batch_name          VARCHAR(160) NOT NULL,
    file_name           VARCHAR(255) NOT NULL,
    uploaded_by         VARCHAR(100) NOT NULL,
    total_records       INTEGER NOT NULL DEFAULT 0,
    matched_count       INTEGER NOT NULL DEFAULT 0,
    unmatched_count     INTEGER NOT NULL DEFAULT 0,
    discrepancy_count   INTEGER NOT NULL DEFAULT 0,
    duplicate_count     INTEGER NOT NULL DEFAULT 0,
    status              VARCHAR(24) NOT NULL CHECK (status IN ('PROCESSING', 'COMPLETED')),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE reconciliation_records (
    id                      UUID PRIMARY KEY,
    batch_id                UUID NOT NULL REFERENCES reconciliation_batches(id),
    external_reference      VARCHAR(64) NOT NULL,
    transaction_reference   VARCHAR(48),
    statement_date          DATE NOT NULL,
    statement_amount        NUMERIC(19, 4) NOT NULL,
    internal_amount         NUMERIC(19, 4),
    entry_direction         VARCHAR(12) NOT NULL CHECK (entry_direction IN ('CREDIT', 'DEBIT')),
    match_status            VARCHAR(32) NOT NULL CHECK (match_status IN ('MATCHED', 'UNMATCHED_EXTERNAL', 'AMOUNT_DISCREPANCY', 'DUPLICATE_STATEMENT', 'MANUALLY_RESOLVED')),
    matched_transaction_id  UUID REFERENCES transactions(id),
    resolution_note         VARCHAR(255),
    resolved_at             TIMESTAMPTZ
);

CREATE INDEX idx_recon_records_batch ON reconciliation_records(batch_id);
CREATE INDEX idx_recon_records_status ON reconciliation_records(match_status);

CREATE TABLE audit_logs (
    id              UUID PRIMARY KEY,
    actor           VARCHAR(100) NOT NULL,
    action          VARCHAR(80) NOT NULL,
    entity_type     VARCHAR(60) NOT NULL,
    entity_id       VARCHAR(64) NOT NULL,
    previous_state  TEXT,
    new_state       TEXT,
    details         TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_logs_created_at ON audit_logs(created_at DESC);
CREATE INDEX idx_audit_logs_entity ON audit_logs(entity_type, entity_id);
