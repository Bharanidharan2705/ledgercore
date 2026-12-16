# Changelog

All notable changes to LedgerCore are documented in this file.

## [1.0.0] - 2026-12-15

### Added
- Double-entry ledger engine using `BigDecimal` (`NUMERIC(19, 4)`) and Flyway-managed PostgreSQL schema.
- Account management module with `CUSTOMER`, `BUSINESS`, and `SYSTEM_CLEARING` account types and lifecycle status transitions.
- Idempotent transaction processor supporting `DEPOSIT`, `WITHDRAWAL`, `TRANSFER`, `REVERSAL`, and `REFUND` with deterministic pessimistic lock ordering.
- CSV bank statement reconciliation engine detecting matches, amount discrepancies, unmatched rows, and statement duplicates, with manual resolution and CSV export.
- Immutable audit log and live PostgreSQL-backed treasury overview console.
- React + TypeScript + Tailwind CSS operations console and Playwright end-to-end verification suite.
