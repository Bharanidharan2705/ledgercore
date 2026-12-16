# LedgerCore — Technical Walkthrough

## 1. End-to-End Flow of a Transfer Request

1. **Client Request (`TransactionsPage.tsx`):** Submits `POST /api/v1/transactions` with `{ idempotencyKey, type: "TRANSFER", amount, currency, sourceAccountId, destinationAccountId, description }`.
2. **Controller Validation (`TransactionController`):** Spring Bean Validation validates positive amount (`>= 0.01`), scale (`<= 4` decimal places), and non-blank `idempotencyKey`.
3. **Idempotency Check (`TransactionService.executeTransaction`):** Queries `transactions.idempotency_key`. If found:
   - Compares normalized amount, transaction type, source, and destination IDs.
   - Returns the existing transaction (or rethrows `InsufficientBalanceException` if the original attempt failed) on exact match; throws HTTP `409 Conflict` (`IDEMPOTENCY_CONFLICT`) on parameter mismatch.
4. **Deadlock-Free Pessimistic Locking:** Sorts `sourceAccountId` and `destinationAccountId` lexicographically by UUID and calls `accountRepository.findByIdForUpdate(...)` (`SELECT ... FOR UPDATE`).
5. **Account & Balance Validation:** Verifies both accounts are `ACTIVE`, currencies match, and `sourceAccount.getBalance().compareTo(normalizedAmount) >= 0`. On insufficient balance, `recordFailedAttempt` opens a `REQUIRES_NEW` transaction to persist a `FAILED` transaction row and an `AuditLog` entry before throwing `InsufficientBalanceException` (`422`).
6. **Balanced Ledger Posting (`LedgerService.postBalancedPair`):** Debits source account, credits destination account, records `balance_after` snapshots on both `LedgerEntry` rows, and persists them inside the same database transaction.
7. **Audit Event (`AuditService.record`):** Appends `TRANSACTION_TRANSFER` to `audit_logs`.

## 2. Reversal & Refund Mechanics

- Calling `POST /api/v1/transactions/{id}/reverse` (or `/refund`) requires the target transaction to be in `COMPLETED` status and not already a `REVERSAL` or `REFUND`.
- The original transaction transitions from `COMPLETED -> REVERSED` (`TransactionStatus.canTransitionTo`), while its original rows and ledger entries remain immutable.
- A new compensating transaction (`related_transaction_id = original.id`) posts opposite `DEBIT` and `CREDIT` ledger lines after locking both involved accounts in ascending UUID order.

## 3. CSV Statement Reconciliation Algorithm

- `ReconciliationService.importStatementCsv` parses CSV rows (`external_reference`, `transaction_reference`, `statement_date`, `amount`, `entry_direction`).
- Preloads internal `COMPLETED` transactions indexed by `reference` (`TXN-...`).
- Tracks `seenExternalRefs` and `seenTxRefs` in sets to flag duplicate lines inside the batch as `DUPLICATE_STATEMENT`.
- Rows matching an internal transaction with exact `BigDecimal.compareTo == 0` become `MATCHED`; mismatched amounts become `AMOUNT_DISCREPANCY`; missing internal references become `UNMATCHED_EXTERNAL`.
- Operators manually resolve exceptions via `PATCH /api/v1/reconciliation/records/{id}/resolve`, transitioning them to `MANUALLY_RESOLVED` with an audit trail entry, and export CSV reports via `GET /api/v1/reconciliation/batches/{id}/export`.
