package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.NotificationResponse;
import com.vidzai.procurement.entity.Notification;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** What a user sees: their own notifications, and marking them as read. */
@Service
public class NotificationInboxService {

    private final NotificationRepository notificationRepository;
    private final UserAccessService userAccessService;

    public NotificationInboxService(NotificationRepository notificationRepository,
                                    UserAccessService userAccessService) {
        this.notificationRepository = notificationRepository;
        this.userAccessService = userAccessService;
    }

    /** The user's own notifications, newest first. */
    @Transactional(readOnly = true)
    public List<NotificationResponse> myNotifications(Long userId) {
        userAccessService.requireUser(userId);
        return notificationRepository.findByUser_IdOrderByCreatedAtDesc(userId).stream()
                .map(NotificationResponse::from).toList();
    }

    /** Only the owner may mark a notification as read (403 otherwise, 404 if it does not exist). */
    @Transactional
    public NotificationResponse markRead(Long notificationId, Long userId) {
        userAccessService.requireUser(userId);
        Notification n = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Notification with ID " + notificationId + " does not exist"));
        if (!n.getUser().getId().equals(userId)) {
            throw new ForbiddenActionException("This notification belongs to another user");
        }
        n.setRead(true);
        return NotificationResponse.from(notificationRepository.save(n));
    }

    /** Returns the count of unread notifications for the user (for the bell badge). */
    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        userAccessService.requireUser(userId);
        return notificationRepository.countByUser_IdAndReadFalse(userId);
    }
}