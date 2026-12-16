package com.ledgercore.ledger;

import com.ledgercore.account.Account;
import com.ledgercore.transaction.FinancialTransaction;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ledger_entries")
public class LedgerEntry {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "transaction_id", nullable = false)
    private FinancialTransaction transaction;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false, length = 12)
    private EntryType entryType;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(name = "balance_after", nullable = false, precision = 19, scale = 4)
    private BigDecimal balanceAfter;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected LedgerEntry() {
    }

    public LedgerEntry(FinancialTransaction transaction, Account account, EntryType entryType,
                       BigDecimal amount, BigDecimal balanceAfter) {
        this.id = UUID.randomUUID();
        this.transaction = transaction;
        this.account = account;
        this.entryType = entryType;
        this.amount = amount.setScale(4, RoundingMode.HALF_UP);
        this.balanceAfter = balanceAfter.setScale(4, RoundingMode.HALF_UP);
        this.createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public FinancialTransaction getTransaction() { return transaction; }
    public Account getAccount() { return account; }
    public EntryType getEntryType() { return entryType; }
    public BigDecimal getAmount() { return amount; }
    public BigDecimal getBalanceAfter() { return balanceAfter; }
    public Instant getCreatedAt() { return createdAt; }
}
