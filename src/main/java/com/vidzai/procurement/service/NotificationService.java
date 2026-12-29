package com.vidzai.procurement.service;

import com.vidzai.procurement.entity.Notification;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.repository.NotificationRepository;
import com.vidzai.procurement.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * In-app notifications (notifications table).
 * Do NOT change the method signatures - other modules call them.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationService(NotificationRepository notificationRepository, UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    /** Notify one user, e.g. the requester when their requisition is approved. */
    @Transactional
    public void notifyUser(Long userId, String type, String title, String message, Long requisitionId) {
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            // A missing user must not break the approval itself.
            log.warn("NOTIFY skipped: user {} does not exist", userId);
            return;
        }
        notificationRepository.save(build(user, type, title, message, requisitionId));
    }

    /** Notify every active user with a role, e.g. all FINANCE users for a level-3 approval. */
    @Transactional
    public void notifyRole(String roleName, String type, String title, String message, Long requisitionId) {
        List<User> users = userRepository.findByRoles_NameAndActiveTrue(roleName);
        if (users.isEmpty()) {
            log.warn("NOTIFY skipped: no active user has role {}", roleName);
            return;
        }
        notificationRepository.saveAll(
                users.stream().map(u -> build(u, type, title, message, requisitionId)).toList());
    }

    /** Notify one user about a purchase order (clicking the notice opens that PO). */
    @Transactional
    public void notifyUserAboutPo(Long userId, String type, String title, String message, Long poId) {
        userRepository.findById(userId).ifPresent(user ->
                notificationRepository.save(build(user, type, title, message, "PURCHASE_ORDER", poId)));
    }

    /** Notify every active user with a role about a purchase order. */
    @Transactional
    public void notifyRoleAboutPo(String roleName, String type, String title, String message, Long poId) {
        notificationRepository.saveAll(userRepository.findByRoles_NameAndActiveTrue(roleName).stream()
                .map(u -> build(u, type, title, message, "PURCHASE_ORDER", poId)).toList());
    }

    private Notification build(User user, String type, String title, String message, Long requisitionId) {
        return build(user, type, title, message, "REQUISITION", requisitionId);
    }

    private Notification build(User user, String type, String title, String message,
                               String referenceType, Long referenceId) {
        Notification n = new Notification();
        n.setUser(user);
        n.setType(cut(type, 40));
        n.setTitle(cut(title, 150));
        n.setMessage(cut(message, 500));
        n.setReferenceType(referenceType);
        n.setReferenceId(referenceId);
        return n;
    }

    private static String cut(String text, int max) {
        return text != null && text.length() > max ? text.substring(0, max) : text;
    }
}