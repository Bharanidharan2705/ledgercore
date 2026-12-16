package com.ledgercore.transaction;

import com.ledgercore.account.Account;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transactions")
public class FinancialTransaction {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 48)
    private String reference;

    @Column(name = "idempotency_key", nullable = false, unique = true, length = 128)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private TransactionType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private TransactionStatus status;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "source_account_id")
    private Account sourceAccount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "destination_account_id")
    private Account destinationAccount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "related_transaction_id")
    private FinancialTransaction relatedTransaction;

    @Column(length = 255)
    private String description;

    @Column(name = "failure_reason", length = 255)
    private String failureReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    protected FinancialTransaction() {
    }

    public FinancialTransaction(String reference, String idempotencyKey, TransactionType type,
                                BigDecimal amount, String currency, Account sourceAccount,
                                Account destinationAccount, FinancialTransaction relatedTransaction,
                                String description) {
        this.id = UUID.randomUUID();
        this.reference = reference;
        this.idempotencyKey = idempotencyKey;
        this.type = type;
        this.status = TransactionStatus.PENDING;
        this.amount = amount.setScale(4, RoundingMode.HALF_UP);
        this.currency = currency;
        this.sourceAccount = sourceAccount;
        this.destinationAccount = destinationAccount;
        this.relatedTransaction = relatedTransaction;
        this.description = description;
        this.createdAt = Instant.now();
    }

    public void markCompleted() {
        transitionTo(TransactionStatus.COMPLETED);
        this.completedAt = Instant.now();
    }

    public void markFailed(String reason) {
        transitionTo(TransactionStatus.FAILED);
        this.failureReason = reason;
        this.completedAt = Instant.now();
    }

    public void markReversed() {
        transitionTo(TransactionStatus.REVERSED);
    }

    private void transitionTo(TransactionStatus next) {
        if (!this.status.canTransitionTo(next)) {
            throw new IllegalStateException("Invalid transaction state transition from " + this.status + " to " + next);
        }
        this.status = next;
    }

    public UUID getId() { return id; }
    public String getReference() { return reference; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public TransactionType getType() { return type; }
    public TransactionStatus getStatus() { return status; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public Account getSourceAccount() { return sourceAccount; }
    public Account getDestinationAccount() { return destinationAccount; }
    public FinancialTransaction getRelatedTransaction() { return relatedTransaction; }
    public String getDescription() { return description; }
    public String getFailureReason() { return failureReason; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getCompletedAt() { return completedAt; }
}
