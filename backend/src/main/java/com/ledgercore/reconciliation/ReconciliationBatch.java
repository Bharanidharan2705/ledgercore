package com.ledgercore.reconciliation;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "reconciliation_batches")
public class ReconciliationBatch {

    @Id
    private UUID id;

    @Column(name = "batch_name", nullable = false, length = 160)
    private String batchName;

    @Column(name = "file_name", nullable = false, length = 255)
    private String fileName;

    @Column(name = "uploaded_by", nullable = false, length = 100)
    private String uploadedBy;

    @Column(name = "total_records", nullable = false)
    private int totalRecords;

    @Column(name = "matched_count", nullable = false)
    private int matchedCount;

    @Column(name = "unmatched_count", nullable = false)
    private int unmatchedCount;

    @Column(name = "discrepancy_count", nullable = false)
    private int discrepancyCount;

    @Column(name = "duplicate_count", nullable = false)
    private int duplicateCount;

    @Column(nullable = false, length = 24)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ReconciliationBatch() {
    }

    public ReconciliationBatch(String batchName, String fileName, String uploadedBy) {
        this.id = UUID.randomUUID();
        this.batchName = batchName;
        this.fileName = fileName;
        this.uploadedBy = uploadedBy;
        this.status = "PROCESSING";
        this.createdAt = Instant.now();
    }

    public void updateCounts(int total, int matched, int unmatched, int discrepancy, int duplicate) {
        this.totalRecords = total;
        this.matchedCount = matched;
        this.unmatchedCount = unmatched;
        this.discrepancyCount = discrepancy;
        this.duplicateCount = duplicate;
        this.status = "COMPLETED";
    }

    public UUID getId() { return id; }
    public String getBatchName() { return batchName; }
    public String getFileName() { return fileName; }
    public String getUploadedBy() { return uploadedBy; }
    public int getTotalRecords() { return totalRecords; }
    public int getMatchedCount() { return matchedCount; }
    public int getUnmatchedCount() { return unmatchedCount; }
    public int getDiscrepancyCount() { return discrepancyCount; }
    public int getDuplicateCount() { return duplicateCount; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
