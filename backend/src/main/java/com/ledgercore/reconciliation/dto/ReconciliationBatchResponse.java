package com.ledgercore.reconciliation.dto;

import com.ledgercore.reconciliation.ReconciliationBatch;
import java.time.Instant;
import java.util.UUID;

public record ReconciliationBatchResponse(
        UUID id,
        String batchName,
        String fileName,
        String uploadedBy,
        int totalRecords,
        int matchedCount,
        int unmatchedCount,
        int discrepancyCount,
        int duplicateCount,
        String status,
        Instant createdAt
) {
    public static ReconciliationBatchResponse from(ReconciliationBatch b) {
        return new ReconciliationBatchResponse(
                b.getId(),
                b.getBatchName(),
                b.getFileName(),
                b.getUploadedBy(),
                b.getTotalRecords(),
                b.getMatchedCount(),
                b.getUnmatchedCount(),
                b.getDiscrepancyCount(),
                b.getDuplicateCount(),
                b.getStatus(),
                b.getCreatedAt()
        );
    }
}
