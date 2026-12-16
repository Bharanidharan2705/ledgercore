# Benchmarks — LedgerCore

## Test Environment

- **Operating System:** Windows 11 (x86_64)
- **Java Runtime:** OpenJDK 25.0.3 (compiling with `--release 21`)
- **Database:** Embedded PostgreSQL 14.15 (in-process local engine via `io.zonky.test:embedded-postgres` with `V1__init_schema.sql`)
- **Connection Pool:** HikariCP (Spring Boot default)
- **Workload:** 10 warmup transfers followed by **100 sequential `TRANSFER` transactions** (`₹25.00` each), each acquiring two `SELECT ... FOR UPDATE` row locks, inserting 1 `transactions` row, 2 `ledger_entries` rows (`DEBIT` + `CREDIT`), updating 2 `accounts` rows, and inserting 1 `audit_logs` row inside an ACID transaction.

## Measured Results (`LedgerConcurrencyBenchmarkTest`)

| Metric | Measured Value |
|---|---|
| Warmup Iterations | 10 transfers |
| Measured Iterations | 100 transfers |
| Average Latency | **72.53 ms** |
| Median Latency (P50) | **71.21 ms** |
| 95th Percentile Latency (P95) | **87.26 ms** |
| Sustained Sequential Throughput | **13.79 TPS** |
| Post-Benchmark Trial Balance | Balanced (`SUM(DEBIT) == SUM(CREDIT)`) |

> **Interpretation:** Sequential single-thread TPS on Windows local disk reflects synchronous fsync commits to PostgreSQL for 6 row mutations per transfer. Concurrent multi-account throughput scales across disjoint account pairs due to row-level locking (`SELECT ... FOR UPDATE`), while transfers sharing a single hot account serialize safely on that row lock.
