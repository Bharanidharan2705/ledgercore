package com.ledgercore.reconciliation;

import com.ledgercore.transaction.FinancialTransaction;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "reconciliation_records")
public class ReconciliationRecord {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private ReconciliationBatch batch;

    @Column(name = "external_reference", nullable = false, length = 64)
    private String externalReference;

    @Column(name = "transaction_reference", length = 48)
    private String transactionReference;

    @Column(name = "statement_date", nullable = false)
    private LocalDate statementDate;

    @Column(name = "statement_amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal statementAmount;

    @Column(name = "internal_amount", precision = 19, scale = 4)
    private BigDecimal internalAmount;

    @Column(name = "entry_direction", nullable = false, length = 12)
    private String entryDirection;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_status", nullable = false, length = 32)
    private MatchStatus matchStatus;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "matched_transaction_id")
    private FinancialTransaction matchedTransaction;

    @Column(name = "resolution_note", length = 255)
    private String resolutionNote;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    protected ReconciliationRecord() {
    }

    public ReconciliationRecord(
            ReconciliationBatch batch,
            String externalReference,
            String transactionReference,
            LocalDate statementDate,
            BigDecimal statementAmount,
            BigDecimal internalAmount,
            String entryDirection,
            MatchStatus matchStatus,
            FinancialTransaction matchedTransaction
    ) {
        this.id = UUID.randomUUID();
        this.batch = batch;
        this.externalReference = externalReference;
        this.transactionReference = transactionReference;
        this.statementDate = statementDate;
        this.statementAmount = statementAmount.setScale(4, RoundingMode.HALF_UP);
        this.internalAmount = internalAmount == null ? null : internalAmount.setScale(4, RoundingMode.HALF_UP);
        this.entryDirection = entryDirection;
        this.matchStatus = matchStatus;
        this.matchedTransaction = matchedTransaction;
    }

    public void resolveManually(FinancialTransaction tx, String note) {
        this.matchStatus = MatchStatus.MANUALLY_RESOLVED;
        if (tx != null) {
            this.matchedTransaction = tx;
            this.internalAmount = tx.getAmount();
            this.transactionReference = tx.getReference();
        }
        this.resolutionNote = note;
        this.resolvedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public ReconciliationBatch getBatch() { return batch; }
    public String getExternalReference() { return externalReference; }
    public String getTransactionReference() { return transactionReference; }
    public LocalDate getStatementDate() { return statementDate; }
    public BigDecimal getStatementAmount() { return statementAmount; }
    public BigDecimal getInternalAmount() { return internalAmount; }
    public String getEntryDirection() { return entryDirection; }
    public MatchStatus getMatchStatus() { return matchStatus; }
    public FinancialTransaction getMatchedTransaction() { return matchedTransaction; }
    public String getResolutionNote() { return resolutionNote; }
    public Instant getResolvedAt() { return resolvedAt; }
}
