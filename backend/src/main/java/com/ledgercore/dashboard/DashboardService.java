package com.ledgercore.dashboard;

import com.ledgercore.account.AccountRepository;
import com.ledgercore.account.AccountStatus;
import com.ledgercore.ledger.EntryType;
import com.ledgercore.ledger.LedgerEntryRepository;
import com.ledgercore.reconciliation.MatchStatus;
import com.ledgercore.reconciliation.ReconciliationRecordRepository;
import com.ledgercore.transaction.FinancialTransaction;
import com.ledgercore.transaction.TransactionRepository;
import com.ledgercore.transaction.TransactionStatus;
import com.ledgercore.transaction.dto.TransactionResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
public class DashboardService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final ReconciliationRecordRepository reconciliationRecordRepository;

    public DashboardService(
            AccountRepository accountRepository,
            TransactionRepository transactionRepository,
            LedgerEntryRepository ledgerEntryRepository,
            ReconciliationRecordRepository reconciliationRecordRepository
    ) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.reconciliationRecordRepository = reconciliationRecordRepository;
    }

    @Transactional(readOnly = true)
    public DashboardSummary getSummary() {
        long activeAccounts = accountRepository.countOperationalByStatus(AccountStatus.ACTIVE);
        long frozenAccounts = accountRepository.countOperationalByStatus(AccountStatus.FROZEN);
        BigDecimal totalCustomerLiquidity = accountRepository.sumCustomerAndBusinessBalances();

        long completedTx = transactionRepository.countByStatus(TransactionStatus.COMPLETED);
        long failedTx = transactionRepository.countByStatus(TransactionStatus.FAILED);
        long reversedTx = transactionRepository.countByStatus(TransactionStatus.REVERSED);
        BigDecimal completedVolume = transactionRepository.sumCompletedVolume();

        BigDecimal totalDebits = ledgerEntryRepository.sumByEntryType(EntryType.DEBIT);
        BigDecimal totalCredits = ledgerEntryRepository.sumByEntryType(EntryType.CREDIT);
        boolean ledgerBalanced = totalDebits.compareTo(totalCredits) == 0;

        long openDiscrepancies = reconciliationRecordRepository.countByMatchStatusIn(List.of(
                MatchStatus.UNMATCHED_EXTERNAL,
                MatchStatus.AMOUNT_DISCREPANCY,
                MatchStatus.DUPLICATE_STATEMENT
        ));

        List<FinancialTransaction> recent = transactionRepository.findRecent(PageRequest.of(0, 8));
        List<TransactionResponse> recentDtos = recent.stream().map(TransactionResponse::from).toList();

        // Build volume breakdown by transaction type from persisted transactions
        Map<String, TypeBreakdown> breakdown = new TreeMap<>();
        for (FinancialTransaction tx : transactionRepository.findAll()) {
            String key = tx.getType().name();
            TypeBreakdown curr = breakdown.getOrDefault(key, new TypeBreakdown(key, 0L, BigDecimal.ZERO));
            BigDecimal addAmt = tx.getStatus() == TransactionStatus.FAILED ? BigDecimal.ZERO : tx.getAmount();
            breakdown.put(key, new TypeBreakdown(key, curr.count() + 1, curr.volume().add(addAmt)));
        }

        return new DashboardSummary(
                activeAccounts,
                frozenAccounts,
                totalCustomerLiquidity,
                completedTx,
                failedTx,
                reversedTx,
                completedVolume,
                totalDebits,
                totalCredits,
                ledgerBalanced,
                openDiscrepancies,
                List.copyOf(breakdown.values()),
                recentDtos
        );
    }

    public record TypeBreakdown(String type, long count, BigDecimal volume) {
    }

    public record DashboardSummary(
            long activeAccounts,
            long frozenAccounts,
            BigDecimal totalCustomerLiquidity,
            long completedTransactions,
            long failedTransactions,
            long reversedTransactions,
            BigDecimal completedVolume,
            BigDecimal totalLedgerDebits,
            BigDecimal totalLedgerCredits,
            boolean ledgerBalanced,
            long openReconciliationExceptions,
            List<TypeBreakdown> volumeByType,
            List<TransactionResponse> recentTransactions
    ) {
    }
}
