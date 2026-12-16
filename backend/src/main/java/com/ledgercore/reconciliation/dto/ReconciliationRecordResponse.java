package com.ledgercore.reconciliation.dto;

import com.ledgercore.reconciliation.MatchStatus;
import com.ledgercore.reconciliation.ReconciliationRecord;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ReconciliationRecordResponse(
        UUID id,
        UUID batchId,
        String externalReference,
        String transactionReference,
        LocalDate statementDate,
        BigDecimal statementAmount,
        BigDecimal internalAmount,
        String entryDirection,
        MatchStatus matchStatus,
        UUID matchedTransactionId,
        String resolutionNote,
        Instant resolvedAt
) {
    public static ReconciliationRecordResponse from(ReconciliationRecord r) {
        return new ReconciliationRecordResponse(
                r.getId(),
                r.getBatch().getId(),
                r.getExternalReference(),
                r.getTransactionReference(),
                r.getStatementDate(),
                r.getStatementAmount(),
                r.getInternalAmount(),
                r.getEntryDirection(),
                r.getMatchStatus(),
                r.getMatchedTransaction() != null ? r.getMatchedTransaction().getId() : null,
                r.getResolutionNote(),
                r.getResolvedAt()
        );
    }
}
