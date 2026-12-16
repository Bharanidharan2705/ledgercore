package com.ledgercore;

import com.ledgercore.account.Account;
import com.ledgercore.account.AccountRepository;
import com.ledgercore.account.AccountService;
import com.ledgercore.account.AccountType;
import com.ledgercore.account.dto.CreateAccountRequest;
import com.ledgercore.ledger.LedgerEntryRepository;
import com.ledgercore.ledger.LedgerService;
import com.ledgercore.reconciliation.ReconciliationBatchRepository;
import com.ledgercore.reconciliation.ReconciliationRecordRepository;
import com.ledgercore.transaction.TransactionRepository;
import com.ledgercore.transaction.TransactionService;
import com.ledgercore.transaction.TransactionType;
import com.ledgercore.transaction.dto.CreateTransactionRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class LedgerConcurrencyBenchmarkTest {

    @Autowired private AccountService accountService;
    @Autowired private TransactionService transactionService;
    @Autowired private LedgerService ledgerService;
    @Autowired private AccountRepository accountRepository;
    @Autowired private TransactionRepository transactionRepository;
    @Autowired private LedgerEntryRepository ledgerEntryRepository;
    @Autowired private ReconciliationBatchRepository batchRepository;
    @Autowired private ReconciliationRecordRepository recordRepository;

    @Test
    void benchmarkSequentialTransferThroughput() {
        recordRepository.deleteAllInBatch();
        batchRepository.deleteAllInBatch();
        ledgerEntryRepository.deleteAllInBatch();
        transactionRepository.deleteAllInBatch();
        accountRepository.deleteAllInBatch();
        accountService.ensureSystemClearingAccount();

        Account src = accountService.createAccount(new CreateAccountRequest(
                "Benchmark Source", "bench-src@example.in", AccountType.BUSINESS, "INR", BigDecimal.ZERO));
        Account dst = accountService.createAccount(new CreateAccountRequest(
                "Benchmark Dest", "bench-dst@example.in", AccountType.BUSINESS, "INR", BigDecimal.ZERO));

        transactionService.executeTransaction(new CreateTransactionRequest(
                "bench-seed", TransactionType.DEPOSIT, new BigDecimal("1000000.00"), "INR",
                null, src.getId(), "Benchmark float"));

        // Warmup 10 transfers
        for (int i = 0; i < 10; i++) {
            transactionService.executeTransaction(new CreateTransactionRequest(
                    "bench-warm-" + i, TransactionType.TRANSFER, new BigDecimal("10.00"), "INR",
                    src.getId(), dst.getId(), "Warmup"));
        }

        int iterations = 100;
        long[] latenciesNs = new long[iterations];
        long totalStart = System.nanoTime();
        for (int i = 0; i < iterations; i++) {
            long t0 = System.nanoTime();
            transactionService.executeTransaction(new CreateTransactionRequest(
                    "bench-run-" + i, TransactionType.TRANSFER, new BigDecimal("25.00"), "INR",
                    src.getId(), dst.getId(), "Benchmark transfer " + i));
            latenciesNs[i] = System.nanoTime() - t0;
        }
        long totalElapsedNs = System.nanoTime() - totalStart;

        Arrays.sort(latenciesNs);
        double avgMs = (totalElapsedNs / 1_000_000.0) / iterations;
        double p50Ms = latenciesNs[iterations / 2] / 1_000_000.0;
        double p95Ms = latenciesNs[(int) (iterations * 0.95)] / 1_000_000.0;
        double tps = iterations / (totalElapsedNs / 1_000_000_000.0);

        System.out.printf("LEDGERCORE_BENCHMARK iterations=%d avg_ms=%.2f p50_ms=%.2f p95_ms=%.2f tps=%.2f%n",
                iterations, avgMs, p50Ms, p95Ms, tps);

        assertThat(ledgerService.getTrialBalance().balanced()).isTrue();
        assertThat(accountService.getAccount(dst.getId()).getBalance()).isEqualByComparingTo("2600.0000");
    }
}
