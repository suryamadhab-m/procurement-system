package com.vidzai.procurement.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * In-app notifications (notifications table).
 * STUB: for now it only prints to the console. Amar saves it to the database in feature/users-audit.
 * Do NOT change the method signatures - other modules call them.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    /** Notify one user, e.g. the requester when their requisition is approved. */
    public void notifyUser(Long userId, String type, String title, String message, Long requisitionId) {
        log.info("NOTIFY user {} [{}] {} - {}", userId, type, title, message);
    }

    /** Notify every active user with a role, e.g. all FINANCE users for a level-3 approval. */
    public void notifyRole(String roleName, String type, String title, String message, Long requisitionId) {
        log.info("NOTIFY role {} [{}] {} - {}", roleName, type, title, message);
    }
}