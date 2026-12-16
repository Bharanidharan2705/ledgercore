# Open-Source Contribution Roadmap — LedgerCore

## Target Upstream Repository

- **Project:** Flyway (`flyway/flyway`)
- **Repository URL:** https://github.com/flyway/flyway
- **Relationship to LedgerCore:** LedgerCore relies on Flyway (`flyway-core` and `flyway-database-postgresql`) to execute deterministic PostgreSQL schema migrations (`V1__init_schema.sql`) across local, test, and containerized environments.

## Contribution Guidelines & Local Setup

1. Review Flyway's contribution guide (`CONTRIBUTING.md` in `flyway/flyway`).
2. Fork and clone the repository locally; build with JDK 17/21 and Maven (`mvn clean compile`).
3. Run PostgreSQL-specific migration integration tests using Testcontainers or a local PostgreSQL instance.

## Potential Contribution Area

- **Focus Area:** Improved diagnostic messages and pre-flight validation for PostgreSQL transactional lock timeouts (`lock_timeout`) and non-transactional statement detection during schema validation (`flyway validate`).
- **Proposed Implementation Strategy:**
  1. Reproduce lock-contention failure scenarios during concurrent application startup against PostgreSQL when `flyway.lockRetryCount` is exceeded.
  2. Add structured warning context identifying the blocking relation/lock mode when PostgreSQL advisory lock acquisition times out.
  3. Write JUnit + PostgreSQL integration tests validating timeout diagnostics without altering default migration locking semantics.

> **Verification Note:** No unverified issue numbers or unsolicited external pull requests are claimed or submitted here. Any contribution should start by checking open issues on `flyway/flyway` and confirming maintainer alignment.
