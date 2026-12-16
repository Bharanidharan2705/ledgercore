# LedgerCore — Transaction Processing & Financial Reconciliation Engine

LedgerCore is a simulated financial operations and double-entry reconciliation platform built with **Java 21, Spring Boot 3, PostgreSQL, Flyway, React, and TypeScript**. It demonstrates monetary precision, idempotent transaction execution, concurrency safety under row-level locks, immutable ledger postings, and CSV statement reconciliation.

> **Simulation Notice:** LedgerCore simulates treasury and customer ledger operations using synthetic accounts and deterministic demonstration data. It does not integrate real payment cards, live banking rails, or external payment networks.

---

## Real-World Problem Statement

Financial platforms routinely suffer from three failure modes when built on naive CRUD updates: floating-point rounding errors, race conditions that allow concurrent withdrawals to overdraw balances, and duplicate postings during network retries. LedgerCore models a double-entry ledger with database-level constraints, deterministic pessimistic locking, idempotency enforcement, and automated external statement reconciliation.

---

## Main Capabilities

- **Account Management:** Create `CUSTOMER` and `BUSINESS` accounts (with optional opening deposit), search/filter by type or status, and transition lifecycle status (`ACTIVE`, `FROZEN`, `CLOSED`) with non-zero close guards.
- **Idempotent Transaction Engine:** Execute `DEPOSIT`, `WITHDRAWAL`, `TRANSFER`, `REVERSAL`, and `REFUND` workflows with explicit state transitions, `idempotency_key` deduplication, conflict detection (`409`), and overdraft rejection (`422`) that leaves balances unchanged while recording failed attempts.
- **Double-Entry Ledger:** Every settled transaction posts balanced `DEBIT` and `CREDIT` rows (`BigDecimal` scale 4, `NUMERIC(19, 4)`) using a `SYSTEM_CLEARING` contra account so `SUM(DEBIT) == SUM(CREDIT)` holds globally.
- **Concurrency Safety:** Transfers and clearing operations acquire PostgreSQL `SELECT ... FOR UPDATE` row locks in ascending UUID order to eliminate deadlocks and lost updates.
- **Reconciliation Engine:** Import CSV bank statements, automatically detect `MATCHED`, `AMOUNT_DISCREPANCY`, `UNMATCHED_EXTERNAL`, and `DUPLICATE_STATEMENT` records, manually resolve exceptions, and export CSV audit reports.
- **Audit Trail & Live Overview:** Persist chronological audit events and derive treasury metrics directly from PostgreSQL.

---

## Application Screenshots

### Treasury & Ledger Overview
![LedgerCore Treasury Overview](docs/screenshots/01-overview.png)

### Transaction Explorer & Post-Execution State
![LedgerCore Transaction Explorer](docs/screenshots/06-functional-result.png)

### Double-Entry Ledger Explorer
![LedgerCore Double-Entry Ledger](docs/screenshots/03-core-feature.png)

### Statement Reconciliation & Mobile Console
| Reconciliation Workspace | Mobile View (390×844) |
|---|---|
| ![Reconciliation Workspace](docs/screenshots/04-analytics-or-history.png) | ![Mobile Overview](docs/screenshots/05-mobile.png) |

---

## Technology Stack

- **Backend:** Java 21 LTS bytecode, Spring Boot 3.5.7, Spring Data JPA, Hibernate 6, Flyway, PostgreSQL 14–16, Apache Commons CSV, Springdoc OpenAPI
- **Frontend:** React 18, TypeScript 5, Vite 6, Tailwind CSS 3, Lucide Icons
- **Testing & QA:** JUnit 5, Mockito, Embedded PostgreSQL (`io.zonky.test:embedded-postgres`), JaCoCo, ESLint, Playwright

---

## Architecture Overview

```mermaid
flowchart LR
    UI["React + TypeScript Console (:5173)"] -->|REST / JSON| API["Spring Boot REST API (:8080)"]
    API --> ACC["AccountService"]
    API --> TX["TransactionService"]
    API --> REC["ReconciliationService"]
    API --> DASH["DashboardService"]

    TX -->|UUID-Ordered Pessimistic Locks| ACC_REPO["AccountRepository"]
    TX -->|Mandatory Tx| LED["LedgerService"]
    TX --> AUD["AuditService"]
    REC --> AUD
    ACC --> AUD

    ACC_REPO --> DB[("PostgreSQL + Flyway")]
    LED --> DB
    REC --> DB
    DASH --> DB
```

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), [docs/TECHNICAL_WALKTHROUGH.md](docs/TECHNICAL_WALKTHROUGH.md), and [docs/ENGINEERING_DECISIONS.md](docs/ENGINEERING_DECISIONS.md) for deeper design details.

---

## Database & Data Model Overview

Schema migrations reside in `backend/src/main/resources/db/migration/V1__init_schema.sql`:

- `accounts`: Holds `CUSTOMER`, `BUSINESS`, and `SYSTEM_CLEARING` accounts (`NUMERIC(19, 4)` balance, `chk_balance_non_negative`, optimistic `@Version`).
- `transactions`: Immutable financial instructions with unique `reference`, unique `idempotency_key`, `type`, `status`, and `related_transaction_id` for reversals/refunds.
- `ledger_entries`: Balanced `DEBIT` and `CREDIT` journal postings with `balance_after` snapshots.
- `reconciliation_batches` & `reconciliation_records`: Imported CSV statement metadata, match classifications, and manual resolution notes.
- `audit_logs`: Chronological record of account, transaction, and reconciliation actions.

---

## Prerequisites & Local Setup

- **Java 21+** (JDK 21 LTS or newer)
- **Maven 3.9+** (or included `mvnw` / `mvnw.cmd`)
- **Node.js 20+** and **npm 10+**
- **PostgreSQL 16** (via native install, `docker compose up -d`, or the zero-setup `local-pg` embedded PostgreSQL profile)

### 1. Environment Configuration

```bash
cp .env.example .env
```

### 2. Database Setup

**Option A — External PostgreSQL (via Docker Compose or local PostgreSQL):**
```bash
docker compose up -d
```
Flyway automatically applies `V1__init_schema.sql` on startup.

**Option B — Zero-config Embedded PostgreSQL (`local-pg` profile):**
Pass `--spring.profiles.active=local-pg` when starting the backend; no external PostgreSQL server is required.

### 3. Build & Run

**Backend (PowerShell / Windows or Bash / Linux):**
```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=local-pg
```
Or build and run the executable JAR:
```bash
cd backend
mvn package -DskipTests
java -jar target/ledgercore-backend-1.0.0.jar --spring.profiles.active=local-pg
```

**Frontend:**
```bash
cd frontend
npm install
npm run dev
```

Open `http://127.0.0.1:5173`. OpenAPI specification is served at `http://127.0.0.1:8080/api-docs` and Swagger UI at `http://127.0.0.1:8080/swagger-ui.html`.

---

## Demonstration Data

On startup with `LEDGERCORE_SEED_DEMO=true`, `DemoDataSeeder` populates six coherent Indian business/customer accounts (`Northstar Logistics Pvt Ltd`, `Kaveri Retail Systems`, `Meridian Cloud India`, `Ananya Deshmukh`, `Rohan Kulkarni`, `Meera Nair`), deposits, transfers, a reversal, a failed overdraft attempt, and a sample HDFC settlement reconciliation batch. Use **Reset Demo Dataset** in the UI (or `POST /api/v1/system/reset-demo`) to restore baseline state. A sample importable CSV is provided at `scripts/demo-statement.csv`.

---

## Testing & Verification Commands

```bash
# Backend unit, PostgreSQL integration, API, and benchmark tests + JaCoCo report
cd backend
mvn test

# Frontend lint, typecheck, and production build
cd frontend
npm run lint
npm run build

# End-to-end Playwright suite (with backend + frontend running)
cd tests/e2e
npm install
npx playwright test
```

---

## API Overview

| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/api/v1/dashboard/summary` | Live PostgreSQL KPIs, volume breakdown, recent events |
| `GET` / `POST` | `/api/v1/accounts` | Search/filter accounts or create account |
| `PATCH` | `/api/v1/accounts/{id}/status` | Transition account status (`ACTIVE`, `FROZEN`, `CLOSED`) |
| `GET` / `POST` | `/api/v1/transactions` | Search transactions or execute idempotent deposit/withdrawal/transfer |
| `GET` | `/api/v1/transactions/{id}` | Inspect transaction with its balanced ledger entries |
| `POST` | `/api/v1/transactions/{id}/reverse` | Post compensating `REVERSAL` transaction |
| `POST` | `/api/v1/transactions/{id}/refund` | Post compensating `REFUND` transaction |
| `GET` | `/api/v1/ledger/entries` | Search immutable double-entry postings |
| `GET` | `/api/v1/ledger/trial-balance` | Verify `totalDebits == totalCredits` |
| `POST` | `/api/v1/reconciliation/import` | Import bank statement CSV and auto-match |
| `PATCH` | `/api/v1/reconciliation/records/{id}/resolve` | Manually resolve reconciliation exception |
| `GET` | `/api/v1/reconciliation/batches/{id}/export` | Export reconciliation report CSV |
| `GET` | `/api/v1/audit-logs` | Search audit trail |

---

## Measured Test & Benchmark Results

- **Backend Automated Tests:** 13/13 passed (`TransactionEngineUnitTest`, `ReconciliationEngineUnitTest`, `LedgerCoreIntegrationTest`, `LedgerCoreApiTest`, `LedgerConcurrencyBenchmarkTest`).
- **JaCoCo Coverage:** **88.52% line coverage** (848/958 lines) across all 48 classes.
- **Playwright Browser E2E:** 3/3 scenarios passed (`1440×900` & `390×844`).
- **Sequential Transfer Benchmark (100 iterations, real PostgreSQL 14.15):** **72.53 ms avg**, **71.21 ms P50**, **87.26 ms P95**, **13.79 TPS**.

See [docs/TEST_REPORT.md](docs/TEST_REPORT.md) and [docs/BENCHMARKS.md](docs/BENCHMARKS.md).

---

## Security Considerations & Known Limitations

- Parameterized JPA queries, explicit CORS origins, `.csv` upload validation, and database `CHECK` constraints are enforced. See [SECURITY.md](SECURITY.md).
- **Limitations:** Single base currency (`INR`) without FX conversion; no multi-operator RBAC/JWT login on the demo console; exact reference matching rather than fuzzy heuristic matching in CSV reconciliation.
- **Future Improvements:** Add JWT operator authentication, multi-currency FX sub-ledgers, and fuzzy date+amount reconciliation suggestions.

---

## License

MIT License — see [LICENSE](LICENSE).
