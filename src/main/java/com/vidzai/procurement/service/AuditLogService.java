package com.vidzai.procurement.service;

import com.vidzai.procurement.entity.AuditLog;
import com.vidzai.procurement.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records who did what (audit_logs table).
 * Do NOT change the method signature - other modules call it.
 */
@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    /** Example: log("REQUISITION", 12L, "SUBMIT", 6L, "PR-2026-00012"). Details are stored in new_value. */
    @Transactional
    public void log(String entityType, Long entityId, String action, Long userId, String details) {
        AuditLog entry = new AuditLog();
        entry.setEntityType(cut(entityType, 50));
        entry.setEntityId(entityId);
        entry.setAction(cut(action, 30));
        entry.setPerformedBy(userId);
        entry.setNewValue(details);
        auditLogRepository.save(entry);
    }

    /** Keeps text inside the column size so a long value never breaks the real action. */
    private static String cut(String text, int max) {
        return text != null && text.length() > max ? text.substring(0, max) : text;
    }
}