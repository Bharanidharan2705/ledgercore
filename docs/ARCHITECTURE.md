# LedgerCore — System Architecture

## 1. Architectural Overview

LedgerCore uses a modular Spring Boot 3 architecture backed by PostgreSQL (managed via Flyway migrations) and a React + TypeScript single-page operations console. Business logic is isolated inside domain services (`account`, `transaction`, `ledger`, `reconciliation`, `audit`, `dashboard`), decoupled from REST controllers and JPA repositories.

```mermaid
flowchart LR
    UI["React + TypeScript Console"] -->|REST / JSON| API["Spring Boot Controllers"]
    API --> TX["TransactionService"]
    API --> ACC["AccountService"]
    API --> REC["ReconciliationService"]
    API --> DASH["DashboardService"]

    TX -->|Pessimistic Row Locks| ACC_REPO["AccountRepository"]
    TX -->|Mandatory Tx| LED["LedgerService"]
    TX --> AUD["AuditService"]
    ACC --> AUD
    REC --> AUD

    LED --> DB[("PostgreSQL + Flyway")]
    ACC_REPO --> DB
    REC --> DB
    DASH --> DB
```

## 2. Core Modules & Boundaries

- **`account`:** Owns customer, business, and system clearing accounts, account numbering (`LC-CUS-*`, `LC-BIZ-*`), lifecycle status (`ACTIVE`, `FROZEN`, `CLOSED`), and `BigDecimal` balance guards.
- **`transaction`:** Implements explicit state transitions (`PENDING -> COMPLETED | FAILED`, `COMPLETED -> REVERSED`), deterministic UUID lock ordering, idempotency verification, and compensating `REVERSAL` / `REFUND` operations.
- **`ledger`:** Enforces double-entry bookkeeping (`Propagation.MANDATORY`) so every settled transaction creates exactly one `DEBIT` entry and one `CREDIT` entry of equal amount (`NUMERIC(19, 4)`).
- **`reconciliation`:** Parses CSV bank statements with Apache Commons CSV, classifies records (`MATCHED`, `AMOUNT_DISCREPANCY`, `UNMATCHED_EXTERNAL`, `DUPLICATE_STATEMENT`), supports manual resolution, and exports CSV reports.
- **`audit`:** Records chronological state changes and financial events; uses `PROPAGATION_REQUIRES_NEW` when persisting failed overdraft attempts so rejected attempts remain auditable even when the outer transaction rolls back.

## 3. Request Lifecycle & Concurrency Control

1. A client submits `POST /api/v1/transactions` with a unique `idempotencyKey`.
2. `TransactionService` checks `transactions.idempotency_key` (backed by a database `UNIQUE` constraint). Identical replays return the previously persisted result; conflicting payloads return HTTP `409 Conflict`.
3. For transfers and reversals involving two accounts, `AccountRepository.findByIdForUpdate` (`SELECT ... FOR UPDATE`) acquires pessimistic write locks in ascending UUID order to eliminate deadlocks under concurrent bidirectional traffic.
4. Balance checks run inside the locked transaction. If insufficient funds exist, a `REQUIRES_NEW` audit/failure record is committed and HTTP `422 Unprocessable Entity` is returned without altering balances or creating ledger rows.
5. On validation success, balanced `DEBIT` and `CREDIT` rows are inserted into `ledger_entries`, updated balances are persisted, and an audit entry is committed atomically.

## 4. Database Design & Invariants

Flyway (`V1__init_schema.sql`) enforces structural guarantees at the storage layer:
- `chk_balance_non_negative`: `(allow_negative = TRUE OR balance >= 0)` ensures operational accounts can never go negative even if a bug bypassed application checks.
- Positive `CHECK (amount > 0)` on both `transactions` and `ledger_entries`.
- Foreign key references preserving historical transaction and ledger integrity without soft/hard deletion.

## 5. Security Boundaries

- Parameterized JPA/JPQL queries prevent SQL injection.
- System clearing accounts (`SYSTEM_CLEARING`, `SYSTEM_FEE`) cannot be created or frozen through public API endpoints.
- Uploaded CSV files are checked for `.csv` extension, required columns, positive numeric amounts, and Spring multipart size limits.
- Allowed CORS origins are explicit via `CORS_ALLOWED_ORIGINS`.
