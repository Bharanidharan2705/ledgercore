# Test Report — LedgerCore

## 1. Automated Test Summary

| Suite | Tooling / Target | Tests Run | Passed | Failed / Errors | Notes |
|---|---|---|---|---|---|
| Backend Unit Tests | JUnit 5 + Mockito (`TransactionEngineUnitTest`, `ReconciliationEngineUnitTest`) | 6 | 6 | 0 | Tests `BigDecimal` scale, overdraft guard, state machine, CSV parsing |
| Backend DB Integration | Spring Boot Test + Real PostgreSQL 14.15 + Flyway (`LedgerCoreIntegrationTest`) | 5 | 5 | 0 | Tests double-entry trial balance, idempotency, 12-thread concurrent withdrawal lock safety, reversals, reconciliation |
| Backend HTTP API Integration | `TestRestTemplate` (`LedgerCoreApiTest`) | 1 | 1 | 0 | Tests REST validation (`400`), overdraft (`422`), search queries, trial balance, audit logs |
| Backend Benchmark | `LedgerConcurrencyBenchmarkTest` | 1 | 1 | 0 | 100 sequential transfers after 10 warmup iterations against PostgreSQL |
| Frontend Static Checks | ESLint + TypeScript `tsc -b` + Vite build | — | Pass | 0 | `0` lint errors, `0` npm audit vulnerabilities |
| End-to-End Browser Tests | Playwright (Chrome, `1440×900` & `390×844`) | 3 | 3 | 0 | Live full-stack workflows across Overview, Accounts, Transactions, Ledger, Reconciliation, Audit |

## 2. Measured Code Coverage (JaCoCo 0.8.13)

Measured across all **48 classes** in `com.ledgercore` with zero excluded modules:
- **Line Coverage:** **88.52%** (848 covered / 958 total lines)
- **Instruction Coverage:** **85.90%** (4,016 covered / 4,675 total instructions)

Key module coverage highlights (from `backend/target/site/jacoco/jacoco.csv`):
- `TransactionService`: 176 / 200 lines (88.0%)
- `ReconciliationService`: 122 / 138 lines (88.4%)
- `DashboardService`: 28 / 28 lines (100.0%)
- `AccountService`: 49 / 59 lines (83.1%)
- `LedgerService`: 17 / 19 lines (89.5%)

## 3. Defects Discovered & Fixed During Verification

1. **PostgreSQL `CHAR(3)` vs Hibernate `VARCHAR(3)` validation error:** Fixed `V1__init_schema.sql` column type so Flyway DDL and JPA entity validation align cleanly.
2. **Concurrent clearing account `ObjectOptimisticLockingFailureException`:** Caught by the 12-thread concurrent withdrawal integration test. Fixed by acquiring `PESSIMISTIC_WRITE` locks on both the operational account and `SYSTEM_CLEARING` account in deterministic ascending UUID order (`lockTwoInOrder`).
3. **PostgreSQL `function lower(bytea) does not exist` on nullable search filters:** Caught by `LedgerCoreApiTest` on `/api/v1/audit-logs`. Fixed by normalizing absent query strings to `""` before binding JPQL parameters.
