package com.ledgercore.ledger;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, UUID> {

    @Query("""
            SELECT le FROM LedgerEntry le
            JOIN FETCH le.transaction tx
            JOIN FETCH le.account acc
            WHERE (:accountId IS NULL OR acc.id = :accountId)
              AND (:entryType IS NULL OR le.entryType = :entryType)
              AND (:txRef = '' OR LOWER(tx.reference) LIKE LOWER(CONCAT('%', :txRef, '%')))
            ORDER BY le.createdAt DESC
            """)
    Page<LedgerEntry> search(
            @Param("accountId") UUID accountId,
            @Param("entryType") EntryType entryType,
            @Param("txRef") String txRef,
            Pageable pageable
    );

    @Query("SELECT le FROM LedgerEntry le JOIN FETCH le.account WHERE le.transaction.id = :transactionId ORDER BY le.entryType ASC")
    List<LedgerEntry> findByTransactionId(@Param("transactionId") UUID transactionId);

    @Query("SELECT COALESCE(SUM(le.amount), 0) FROM LedgerEntry le WHERE le.entryType = :entryType")
    BigDecimal sumByEntryType(@Param("entryType") EntryType entryType);
}
