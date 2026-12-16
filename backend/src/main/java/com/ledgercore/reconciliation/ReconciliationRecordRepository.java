package com.ledgercore.reconciliation;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ReconciliationRecordRepository extends JpaRepository<ReconciliationRecord, UUID> {

    @Query("SELECT r FROM ReconciliationRecord r LEFT JOIN FETCH r.matchedTransaction WHERE r.batch.id = :batchId ORDER BY r.statementDate DESC, r.externalReference ASC")
    List<ReconciliationRecord> findByBatchIdWithTransaction(@Param("batchId") UUID batchId);

    long countByMatchStatusIn(List<MatchStatus> statuses);
}
