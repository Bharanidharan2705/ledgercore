# Résumé Bullet Points — LedgerCore

- Engineered **LedgerCore**, a modular **Java 21 / Spring Boot / PostgreSQL** financial transaction and double-entry ledger engine enforcing `BigDecimal` (`NUMERIC(19, 4)`) precision, client idempotency keys, and deadlock-free `SELECT ... FOR UPDATE` row locking across concurrent transfers and reversals.
- Built a CSV bank statement **reconciliation engine** and immutable audit trail with Flyway-managed DDL migrations, classifying matches, amount discrepancies, duplicates, and unmatched items with manual resolution and CSV report export.
- Validated transactional invariants through **13 JUnit/PostgreSQL tests** (achieving **88.52% JaCoCo line coverage**, including a 12-thread concurrent withdrawal stress test and a 100-transfer benchmark at **71.21 ms P50**) and **3 Playwright end-to-end browser workflows** against a React + TypeScript console.
