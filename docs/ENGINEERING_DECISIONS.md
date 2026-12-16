# Engineering Decisions — LedgerCore

## 1. Double-Entry Contra Clearing Account vs. Single-Sided Deposits

- **Decision:** Model external deposits and withdrawals using an internal `SYSTEM_CLEARING` contra account (`LC-SYS-CLEARING-01`, `allow_negative = true`).
- **Alternatives Considered:** Creating single-sided `CREDIT` rows for deposits and `DEBIT` rows for withdrawals without a balancing leg.
- **Trade-offs:** Adding a clearing account doubles the row count for external funding/payouts, but guarantees a strict mathematical invariant: `SUM(DEBIT) == SUM(CREDIT)` across the entire `ledger_entries` table at every point in time.

## 2. Pessimistic Write Locking with Deterministic UUID Ordering vs. Optimistic Locking Only

- **Decision:** Acquire `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`) locks ordered by `sourceId.compareTo(destId)` for account mutations, while retaining `@Version` on `Account` as an additional safeguard.
- **Alternatives Considered:** Pure `@Version` optimistic locking with retry loops.
- **Trade-offs:** Under high contention on a hot treasury account, optimistic locking produces repeated `OptimisticLockException` failures and retry storms. Deterministic pessimistic locking serializes mutations per account cleanly without deadlocks.

## 3. `PROPAGATION_REQUIRES_NEW` for Failed Transaction Logging

- **Decision:** Persist `FAILED` overdraft attempts in an isolated `REQUIRES_NEW` transaction before throwing `InsufficientBalanceException` (HTTP `422`).
- **Alternatives Considered:** Letting Spring roll back the failed attempt silently and returning `422` only.
- **Trade-offs:** Slightly higher complexity in `TransactionService`, but operations teams gain an accurate database-backed count of failed attempts and full audit visibility.

## 4. PostgreSQL + Flyway with Optional In-Process `local-pg` Profile

- **Decision:** Target PostgreSQL as the primary database (`postgres` profile) with Flyway DDL migrations, while providing a `local-pg` profile backed by `io.zonky.test:embedded-postgres` for local evaluation and integration testing.
- **Alternatives Considered:** Using H2 in-memory database for tests.
- **Trade-offs:** Using real PostgreSQL binaries in tests catches genuine PostgreSQL constraint behavior (`NUMERIC(19,4)`, `SELECT ... FOR UPDATE`, `CHECK` constraints) that H2 can mask.
