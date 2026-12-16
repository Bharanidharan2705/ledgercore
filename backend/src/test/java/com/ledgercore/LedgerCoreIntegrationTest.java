package com.ledgercore;

import com.ledgercore.account.Account;
import com.ledgercore.account.AccountRepository;
import com.ledgercore.account.AccountService;
import com.ledgercore.account.AccountStatus;
import com.ledgercore.account.AccountType;
import com.ledgercore.account.dto.CreateAccountRequest;
import com.ledgercore.account.dto.UpdateAccountStatusRequest;
import com.ledgercore.common.BusinessException;
import com.ledgercore.common.InsufficientBalanceException;
import com.ledgercore.dashboard.DashboardService;
import com.ledgercore.ledger.LedgerEntryRepository;
import com.ledgercore.ledger.LedgerService;
import com.ledgercore.reconciliation.MatchStatus;
import com.ledgercore.reconciliation.ReconciliationBatchRepository;
import com.ledgercore.reconciliation.ReconciliationRecordRepository;
import com.ledgercore.reconciliation.ReconciliationService;
import com.ledgercore.reconciliation.dto.ReconciliationBatchResponse;
import com.ledgercore.reconciliation.dto.ReconciliationRecordResponse;
import com.ledgercore.reconciliation.dto.ResolveRecordRequest;
import com.ledgercore.transaction.TransactionRepository;
import com.ledgercore.transaction.TransactionService;
import com.ledgercore.transaction.TransactionStatus;
import com.ledgercore.transaction.TransactionType;
import com.ledgercore.transaction.dto.CreateTransactionRequest;
import com.ledgercore.transaction.dto.ReversalRequest;
import com.ledgercore.transaction.dto.TransactionResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class LedgerCoreIntegrationTest {

    @Autowired private AccountService accountService;
    @Autowired private TransactionService transactionService;
    @Autowired private LedgerService ledgerService;
    @Autowired private ReconciliationService reconciliationService;
    @Autowired private DashboardService dashboardService;

    @Autowired private AccountRepository accountRepository;
    @Autowired private TransactionRepository transactionRepository;
    @Autowired private LedgerEntryRepository ledgerEntryRepository;
    @Autowired private ReconciliationBatchRepository batchRepository;
    @Autowired private ReconciliationRecordRepository recordRepository;

    @BeforeEach
    void cleanDatabase() {
        recordRepository.deleteAllInBatch();
        batchRepository.deleteAllInBatch();
        ledgerEntryRepository.deleteAllInBatch();
        transactionRepository.deleteAllInBatch();
        accountRepository.deleteAllInBatch();
        accountService.ensureSystemClearingAccount();
    }

    @Test
    void endToEndDepositTransferReversalAndTrialBalance() {
        Account alice = accountService.createAccount(new CreateAccountRequest(
                "Alice Nair", "alice@example.in", AccountType.CUSTOMER, "INR", BigDecimal.ZERO));
        Account bob = accountService.createAccount(new CreateAccountRequest(
                "Bob Traders", "bob@example.in", AccountType.BUSINESS, "INR", BigDecimal.ZERO));

        TransactionResponse dep = transactionService.executeTransaction(new CreateTransactionRequest(
                "key-dep-1", TransactionType.DEPOSIT, new BigDecimal("1500.00"), "INR",
                null, alice.getId(), "Initial funding"));
        assertThat(dep.status()).isEqualTo(TransactionStatus.COMPLETED);
        assertThat(dep.ledgerEntries()).hasSize(2);

        TransactionResponse tr = transactionService.executeTransaction(new CreateTransactionRequest(
                "key-tr-1", TransactionType.TRANSFER, new BigDecimal("400.00"), "INR",
                alice.getId(), bob.getId(), "Invoice settlement"));
        assertThat(accountService.getAccount(alice.getId()).getBalance()).isEqualByComparingTo("1100.0000");
        assertThat(accountService.getAccount(bob.getId()).getBalance()).isEqualByComparingTo("400.0000");

        // Reverse transfer — preserves original record and restores balances
        TransactionResponse rev = transactionService.reverseOrRefund(
                tr.id(), TransactionType.REVERSAL, new ReversalRequest("key-rev-1", "Order cancelled"));
        assertThat(rev.type()).isEqualTo(TransactionType.REVERSAL);
        assertThat(transactionService.getTransactionWithEntries(tr.id()).status()).isEqualTo(TransactionStatus.REVERSED);
        assertThat(accountService.getAccount(alice.getId()).getBalance()).isEqualByComparingTo("1500.0000");
        assertThat(accountService.getAccount(bob.getId()).getBalance()).isEqualByComparingTo("0.0000");

        LedgerService.LedgerBalanceSummary trial = ledgerService.getTrialBalance();
        assertThat(trial.balanced()).isTrue();
        assertThat(trial.totalDebits()).isEqualByComparingTo("2300.0000");
        assertThat(trial.totalCredits()).isEqualByComparingTo("2300.0000");
    }

    @Test
    void idempotencyPreventsDuplicateExecutionAndRejectsPayloadMismatch() {
        Account acc = accountService.createAccount(new CreateAccountRequest(
                "Vikram Rao", "vikram@example.in", AccountType.CUSTOMER, "INR", BigDecimal.ZERO));

        CreateTransactionRequest req = new CreateTransactionRequest(
                "idem-unique-1", TransactionType.DEPOSIT, new BigDecimal("750.00"), "INR",
                null, acc.getId(), "NEFT credit");

        TransactionResponse first = transactionService.executeTransaction(req);
        TransactionResponse replay = transactionService.executeTransaction(req);

        assertThat(replay.id()).isEqualTo(first.id());
        assertThat(accountService.getAccount(acc.getId()).getBalance()).isEqualByComparingTo("750.0000");

        CreateTransactionRequest conflicting = new CreateTransactionRequest(
                "idem-unique-1", TransactionType.DEPOSIT, new BigDecimal("900.00"), "INR",
                null, acc.getId(), "Tampered amount");

        assertThatThrownBy(() -> transactionService.executeTransaction(conflicting))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("different transaction parameters");
    }

    @Test
    void insufficientBalanceLeavesBalanceUnchangedAndRecordsFailedTransaction() {
        Account acc = accountService.createAccount(new CreateAccountRequest(
                "Sneha Iyer", "sneha@example.in", AccountType.CUSTOMER, "INR", BigDecimal.ZERO));
        transactionService.executeTransaction(new CreateTransactionRequest(
                "dep-sneha", TransactionType.DEPOSIT, new BigDecimal("200.00"), "INR",
                null, acc.getId(), "Deposit"));

        assertThatThrownBy(() -> transactionService.executeTransaction(new CreateTransactionRequest(
                "wdr-overdraft", TransactionType.WITHDRAWAL, new BigDecimal("500.00"), "INR",
                acc.getId(), null, "Overdraft attempt")))
                .isInstanceOf(InsufficientBalanceException.class);

        assertThat(accountService.getAccount(acc.getId()).getBalance()).isEqualByComparingTo("200.0000");
        assertThat(transactionRepository.countByStatus(TransactionStatus.FAILED)).isEqualTo(1);
        assertThat(ledgerService.getTrialBalance().balanced()).isTrue();
    }

    @Test
    void concurrentWithdrawalsCannotOverdrawAccountBalance() throws Exception {
        Account acc = accountService.createAccount(new CreateAccountRequest(
                "Concurrency Vault", "vault@example.in", AccountType.BUSINESS, "INR", BigDecimal.ZERO));
        transactionService.executeTransaction(new CreateTransactionRequest(
                "seed-concurrent", TransactionType.DEPOSIT, new BigDecimal("1000.00"), "INR",
                null, acc.getId(), "Vault funding"));

        int threads = 12;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();

        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    transactionService.executeTransaction(new CreateTransactionRequest(
                            "conc-wdr-" + idx, TransactionType.WITHDRAWAL, new BigDecimal("300.00"), "INR",
                            acc.getId(), null, "Concurrent withdrawal " + idx));
                    succeeded.incrementAndGet();
                } catch (InsufficientBalanceException ex) {
                    rejected.incrementAndGet();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }));
        }

        ready.await(5, TimeUnit.SECONDS);
        start.countDown();
        for (Future<?> f : futures) {
            f.get(15, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(succeeded.get()).isEqualTo(3);
        assertThat(rejected.get()).isEqualTo(9);
        assertThat(accountService.getAccount(acc.getId()).getBalance()).isEqualByComparingTo("100.0000");
        assertThat(ledgerService.getTrialBalance().balanced()).isTrue();
    }

    @Test
    void reconciliationDetectsMatchesDiscrepanciesDuplicatesAndSupportsManualResolution() {
        Account acc = accountService.createAccount(new CreateAccountRequest(
                "Recon Merchant", "recon@example.in", AccountType.BUSINESS, "INR", BigDecimal.ZERO));
        TransactionResponse dep = transactionService.executeTransaction(new CreateTransactionRequest(
                "recon-dep-1", TransactionType.DEPOSIT, new BigDecimal("2500.00"), "INR",
                null, acc.getId(), "Settlement"));

        LocalDate today = LocalDate.now();
        String csv = String.join("\n",
                "external_reference,transaction_reference,statement_date,amount,entry_direction",
                "EXT-01," + dep.reference() + "," + today + ",2500.00,CREDIT",
                "EXT-02," + dep.reference() + "," + today + ",2500.00,CREDIT",
                "EXT-03,TXN-MISSING-999," + today + ",180.00,DEBIT"
        );

        ReconciliationBatchResponse batch = reconciliationService.importStatementCsv("Test Batch", "test.csv", csv);
        assertThat(batch.matchedCount()).isEqualTo(1);
        assertThat(batch.duplicateCount()).isEqualTo(1);
        assertThat(batch.unmatchedCount()).isEqualTo(1);

        List<ReconciliationRecordResponse> records = reconciliationService.getBatchRecords(batch.id());
        UUID unmatchedId = records.stream()
                .filter(r -> r.matchStatus() == MatchStatus.UNMATCHED_EXTERNAL)
                .findFirst().orElseThrow().id();

        ReconciliationRecordResponse resolved = reconciliationService.resolveRecord(
                unmatchedId, new ResolveRecordRequest(null, "Verified bank fee adjustment"));
        assertThat(resolved.matchStatus()).isEqualTo(MatchStatus.MANUALLY_RESOLVED);

        String exportedCsv = reconciliationService.exportBatchReportCsv(batch.id());
        assertThat(exportedCsv).contains("MANUALLY_RESOLVED").contains("Verified bank fee adjustment");

        DashboardService.DashboardSummary summary = dashboardService.getSummary();
        assertThat(summary.ledgerBalanced()).isTrue();
        assertThat(summary.completedTransactions()).isEqualTo(1);

        // Frozen account cannot transact
        accountService.updateStatus(acc.getId(), new UpdateAccountStatusRequest(AccountStatus.FROZEN, "Audit hold"));
        assertThatThrownBy(() -> transactionService.executeTransaction(new CreateTransactionRequest(
                "frozen-dep", TransactionType.DEPOSIT, new BigDecimal("10.00"), "INR",
                null, acc.getId(), "Blocked deposit")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("FROZEN");
    }
}
