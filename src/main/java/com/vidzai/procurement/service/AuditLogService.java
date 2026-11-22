package com.vidzai.procurement.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Records who did what (audit_logs table).
 * STUB: for now it only prints to the console. Amar saves it to the database in feature/users-audit.
 * Do NOT change the method signature - other modules call it.
 */
@Service
public class AuditLogService {

    private static final Logger log = LoggerFactory.getLogger(AuditLogService.class);

    /** Example: log("REQUISITION", 12L, "SUBMIT", 6L, "PR-2026-00012"). */
    public void log(String entityType, Long entityId, String action, Long userId, String details) {
        log.info("AUDIT {} #{} {} by user {} : {}", entityType, entityId, action, userId, details);
    }
}