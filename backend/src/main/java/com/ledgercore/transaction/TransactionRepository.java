package com.ledgercore.transaction;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TransactionRepository extends JpaRepository<FinancialTransaction, UUID> {

    Optional<FinancialTransaction> findByIdempotencyKey(String idempotencyKey);

    Optional<FinancialTransaction> findByReference(String reference);

    @Query("""
            SELECT t FROM FinancialTransaction t
            LEFT JOIN FETCH t.sourceAccount s
            LEFT JOIN FETCH t.destinationAccount d
            WHERE (:type IS NULL OR t.type = :type)
              AND (:status IS NULL OR t.status = :status)
              AND (:accountId IS NULL OR (s.id = :accountId OR d.id = :accountId))
              AND (:query = '' OR LOWER(t.reference) LIKE LOWER(CONCAT('%', :query, '%'))
                   OR LOWER(COALESCE(t.description, '')) LIKE LOWER(CONCAT('%', :query, '%')))
            ORDER BY t.createdAt DESC
            """)
    Page<FinancialTransaction> search(
            @Param("type") TransactionType type,
            @Param("status") TransactionStatus status,
            @Param("accountId") UUID accountId,
            @Param("query") String query,
            Pageable pageable
    );

    long countByStatus(TransactionStatus status);

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM FinancialTransaction t WHERE t.status = 'COMPLETED'")
    BigDecimal sumCompletedVolume();

    @Query("SELECT t FROM FinancialTransaction t LEFT JOIN FETCH t.sourceAccount LEFT JOIN FETCH t.destinationAccount ORDER BY t.createdAt DESC")
    List<FinancialTransaction> findRecent(Pageable pageable);

    @Query("SELECT t FROM FinancialTransaction t WHERE t.status = 'COMPLETED' AND t.type IN ('DEPOSIT', 'WITHDRAWAL', 'TRANSFER')")
    List<FinancialTransaction> findAllReconcilable();
}
