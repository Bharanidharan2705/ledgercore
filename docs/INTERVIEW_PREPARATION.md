# Interview Preparation — LedgerCore

This guide prepares a student to explain, defend, and live-demo every layer of LedgerCore in backend, Java, FinTech, and database engineering interviews.

---

### 1. Why did you use `BigDecimal` and `NUMERIC(19, 4)` instead of `double` or `float`?
**Answer:** Binary floating-point types (`double`, `float`) cannot represent base-10 fractions like `0.1` or `0.01` exactly, causing cumulative rounding drift in financial sums. `BigDecimal` with fixed scale 4 (`RoundingMode.HALF_UP`) and PostgreSQL `NUMERIC(19, 4)` preserve exact decimal arithmetic across deposits, transfers, and trial balance checks.

### 2. How does LedgerCore guarantee true double-entry bookkeeping for external deposits and withdrawals?
**Answer:** External cash inflows and outflows post against a dedicated contra account (`LC-SYS-CLEARING-01`, `AccountType.SYSTEM_CLEARING`, `allowNegative = true`). A deposit debits `SYSTEM_CLEARING` and credits the customer account; a withdrawal debits the customer account and credits `SYSTEM_CLEARING`. Consequently, `SUM(DEBIT)` always equals `SUM(CREDIT)` across `ledger_entries`.

### 3. How do you prevent race conditions when two concurrent withdrawals hit the same account?
**Answer:** `TransactionService` acquires row-level pessimistic write locks (`SELECT ... FOR UPDATE` via `@Lock(LockModeType.PESSIMISTIC_WRITE)` in `AccountRepository.findByIdForUpdate`) before reading the balance and applying the debit. Concurrent transactions block until the first commits or rolls back, preventing lost updates and negative balances. This is verified in `LedgerCoreIntegrationTest.concurrentWithdrawalsCannotOverdrawAccountBalance`.

### 4. How do you prevent database deadlocks during concurrent bidirectional transfers (`A -> B` and `B -> A`)?
**Answer:** Before calling `findByIdForUpdate`, `TransactionService` compares `sourceAccountId.compareTo(destinationAccountId)` and always locks the smaller UUID first. Because every transaction acquires row locks in a strict global total order, circular wait conditions cannot occur.

### 5. How does idempotency work if a client retries a timed-out request?
**Answer:** Every write request carries a client-generated `idempotencyKey` backed by a `UNIQUE` constraint on `transactions.idempotency_key`. On replay, `TransactionService` detects the existing key, verifies that `type`, `amount`, `sourceAccountId`, and `destinationAccountId` match the original request, and returns the stored response without re-posting ledger entries. If the key is reused with different parameters, it throws `409 Conflict` (`IDEMPOTENCY_CONFLICT`).

### 6. Why did you use `PROPAGATION_REQUIRES_NEW` when recording insufficient-funds failures?
**Answer:** Throwing `InsufficientBalanceException` triggers a rollback of the outer `@Transactional` method so no account balances or ledger entries change. Executing `recordFailedAttempt` inside `TransactionTemplate` with `PROPAGATION_REQUIRES_NEW` commits the `FAILED` transaction record and `AuditLog` in a separate database transaction, ensuring failed attempts appear accurately in the database and dashboard metrics.

### 7. What happens to historical records when a transaction is reversed or refunded?
**Answer:** LedgerCore never deletes or overwrites financial history. `reverseOrRefund` transitions the original transaction's status from `COMPLETED` to `REVERSED` (enforced by `TransactionStatus.canTransitionTo`), keeps its original `ledger_entries` intact, and creates a new compensating `REVERSAL` or `REFUND` transaction with `related_transaction_id` pointing to the original and opposite `DEBIT`/`CREDIT` postings.

### 8. Why does `accounts` have both `allow_negative` and a database `CHECK` constraint?
**Answer:** Defense in depth. Java's `Account.debit()` throws `IllegalStateException` if an operational account would dip below zero, and PostgreSQL's `chk_balance_non_negative` (`allow_negative = TRUE OR balance >= 0`) guarantees that even direct SQL or a future service bug cannot corrupt operational account balances.

### 9. Why did you include both `@Version` and `PESSIMISTIC_WRITE` on `Account`?
**Answer:** `PESSIMISTIC_WRITE` serializes concurrent balance mutations inside `TransactionService`, while `@Version` provides optimistic concurrency protection if any future code path updates `Account` outside a pessimistic lock.

### 10. How does the reconciliation engine classify bank statement CSV rows?
**Answer:** It checks each parsed row against two sets (`seenExternalRefs` and `seenTxRefs`) for in-batch duplicates (`DUPLICATE_STATEMENT`), then looks up the internal `COMPLETED` transaction by `transaction_reference`. Missing references become `UNMATCHED_EXTERNAL`, unequal `BigDecimal` amounts become `AMOUNT_DISCREPANCY`, and exact matches become `MATCHED`.

### 11. Why did you configure `spring.jpa.open-in-view: false`?
**Answer:** Disabling Open Session in View prevents lazy-loading database queries from firing unexpectedly during JSON serialization in the web layer, forcing explicit `JOIN FETCH` queries in repositories and keeping transaction boundaries clear.

### 12. Why use Flyway with `hibernate.ddl-auto: validate` instead of `ddl-auto: update`?
**Answer:** `ddl-auto: update` is unsafe for production schemas because it cannot safely manage constraint renames, backfills, or rollbacks. Flyway versions schema changes explicitly in `V1__init_schema.sql`, and `validate` guarantees JPA entity mappings match the actual PostgreSQL schema on startup.

### 13. How are integration tests executed without mocking away PostgreSQL behavior?
**Answer:** The `test` profile starts an in-process PostgreSQL engine via `io.zonky.test:embedded-postgres`, runs Flyway migrations against it, and executes real `SELECT ... FOR UPDATE`, constraint checks, and concurrent thread pools via `LedgerCoreIntegrationTest`.

### 14. What security risks exist in CSV reconciliation uploads and how are they mitigated?
**Answer:** Oversized uploads can exhaust memory/disk, malformed rows can cause parsing crashes, and non-CSV payloads may be uploaded. LedgerCore checks `.csv` extension, enforces Spring multipart file-size limits (`MaxUploadSizeExceededException -> 413`), requires explicit column headers, and validates positive numeric amounts.

### 15. What are the main known limitations of LedgerCore right now?
**Answer:** (1) Single base currency (`INR`) enforcement without FX conversion rates, (2) no operator JWT/RBAC authentication in the demo console (`actor` defaults to `ops-console`), and (3) reconciliation matching relies primarily on `transaction_reference` exact matching rather than fuzzy date/amount heuristics.

### 16. How would you scale LedgerCore if write throughput grew 100x?
**Answer:** Partition `ledger_entries` and `audit_logs` by creation timestamp, introduce hash-sharded clearing sub-accounts to eliminate contention on the single `LC-SYS-CLEARING-01` row during deposits/withdrawals, and offload dashboard aggregations to materialized views or read replicas.
