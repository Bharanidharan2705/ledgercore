# Contributing to LedgerCore

Thank you for your interest in contributing to LedgerCore.

## Development Workflow

1. Fork the repository and create a feature branch from `main`.
2. Ensure backend changes preserve double-entry invariants (`SUM(DEBIT) == SUM(CREDIT)`) and include JUnit unit/integration tests.
3. Run the backend test suite (`mvn test`) and frontend checks (`npm run lint && npm run build`) before opening a pull request.
4. Keep Flyway migrations immutable once merged; add new versioned migrations (`V2__...`, `V3__...`) for schema changes.

## Commit Guidelines

Use clear, imperative commit messages describing the actual change (e.g., `Add pessimistic lock ordering for bidirectional transfers`).
