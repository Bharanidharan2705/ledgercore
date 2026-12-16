package com.ledgercore.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void record(String actor, String action, String entityType, String entityId,
                       String previousState, String newState, String details) {
        AuditLog entry = new AuditLog(actor, action, entityType, entityId, previousState, newState, details);
        auditLogRepository.save(entry);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordIndependent(String actor, String action, String entityType, String entityId,
                                  String previousState, String newState, String details) {
        AuditLog entry = new AuditLog(actor, action, entityType, entityId, previousState, newState, details);
        auditLogRepository.save(entry);
    }

    @Transactional(readOnly = true)
    public Page<AuditLog> search(String entityType, String action, String query, int page, int size) {
        return auditLogRepository.search(
                cleanOrEmpty(entityType),
                cleanOrEmpty(action),
                cleanOrEmpty(query),
                PageRequest.of(page, Math.min(size, 100))
        );
    }

    private static String cleanOrEmpty(String value) {
        return (value == null || value.isBlank()) ? "" : value.trim();
    }
}
