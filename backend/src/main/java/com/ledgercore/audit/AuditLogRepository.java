package com.ledgercore.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

    @Query("""
            SELECT a FROM AuditLog a
            WHERE (:entityType = '' OR a.entityType = :entityType)
              AND (:action = '' OR a.action = :action)
              AND (:query = '' OR LOWER(COALESCE(a.details, '')) LIKE LOWER(CONCAT('%', :query, '%'))
                   OR LOWER(a.entityId) LIKE LOWER(CONCAT('%', :query, '%')))
            ORDER BY a.createdAt DESC
            """)
    Page<AuditLog> search(
            @Param("entityType") String entityType,
            @Param("action") String action,
            @Param("query") String query,
            Pageable pageable
    );
}
