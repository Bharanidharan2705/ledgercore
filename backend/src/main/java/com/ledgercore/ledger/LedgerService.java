package com.ledgercore.ledger;

import com.ledgercore.account.Account;
import com.ledgercore.transaction.FinancialTransaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
public class LedgerService {

    private final LedgerEntryRepository ledgerEntryRepository;

    public LedgerService(LedgerEntryRepository ledgerEntryRepository) {
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    /**
     * Records a balanced double-entry posting pair (one DEBIT and one CREDIT of identical amount).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void postBalancedPair(FinancialTransaction transaction, Account debitAccount, Account creditAccount, BigDecimal amount) {
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Ledger posting amount must be positive");
        }
        if (debitAccount.getId().equals(creditAccount.getId())) {
            throw new IllegalArgumentException("Debit and credit accounts must be distinct");
        }

        debitAccount.debit(amount);
        creditAccount.credit(amount);

        LedgerEntry debitEntry = new LedgerEntry(transaction, debitAccount, EntryType.DEBIT, amount, debitAccount.getBalance());
        LedgerEntry creditEntry = new LedgerEntry(transaction, creditAccount, EntryType.CREDIT, amount, creditAccount.getBalance());

        ledgerEntryRepository.saveAll(List.of(debitEntry, creditEntry));
    }

    @Transactional(readOnly = true)
    public Page<LedgerEntryResponse> searchEntries(UUID accountId, EntryType entryType, String txRef, int page, int size) {
        String cleanRef = (txRef == null || txRef.isBlank()) ? "" : txRef.trim();
        return ledgerEntryRepository.search(accountId, entryType, cleanRef, PageRequest.of(page, Math.min(size, 100)))
                .map(LedgerEntryResponse::from);
    }

    @Transactional(readOnly = true)
    public LedgerBalanceSummary getTrialBalance() {
        BigDecimal totalDebits = ledgerEntryRepository.sumByEntryType(EntryType.DEBIT);
        BigDecimal totalCredits = ledgerEntryRepository.sumByEntryType(EntryType.CREDIT);
        return new LedgerBalanceSummary(totalDebits, totalCredits, totalDebits.compareTo(totalCredits) == 0);
    }

    public record LedgerBalanceSummary(BigDecimal totalDebits, BigDecimal totalCredits, boolean balanced) {
    }
}
