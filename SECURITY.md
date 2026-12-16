# Security Policy — LedgerCore

## Scope & Simulation Notice

LedgerCore is an educational and portfolio software engineering project demonstrating double-entry transaction processing and reconciliation patterns. It does **not** process real payment cards, connect to live banking rails, or hold a PCI-DSS or SOC 2 certification.

## Implemented Controls

- **Monetary Precision & Integrity:** Monetary quantities use `BigDecimal` (`NUMERIC(19, 4)`) with database `CHECK` constraints preventing negative operational balances.
- **SQL Injection Prevention:** All queries use Spring Data JPA parameterized bindings.
- **CORS Restrictions:** Allowed origins are explicitly configured via `CORS_ALLOWED_ORIGINS`.
- **Upload Validation:** Reconciliation imports validate `.csv` extension, positive amounts, required headers, and Spring multipart size limits.
- **Secrets Hygiene:** Database credentials are supplied via environment variables and excluded from version control via `.gitignore`.

## Known Limitations

- The demonstration operations console does not enforce multi-user authentication/RBAC out of the box (`actor` is recorded as `ops-console`); adding OAuth2/JWT operator authentication is recommended prior to multi-operator deployment.
- No hardware security module (HSM) or cryptographic ledger hash-chaining is implemented.
