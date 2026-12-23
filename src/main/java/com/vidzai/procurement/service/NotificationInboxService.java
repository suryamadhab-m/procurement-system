
package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.NotificationResponse;
import com.vidzai.procurement.entity.Notification;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class NotificationInboxService {

    private final NotificationRepository notificationRepository;
    private final UserAccessService userAccessService;

    public NotificationInboxService(
            NotificationRepository notificationRepository,
            UserAccessService userAccessService) {

        this.notificationRepository = notificationRepository;
        this.userAccessService = userAccessService;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> myNotifications(Long userId) {

        userAccessService.requireUser(userId);

        return notificationRepository
                .findByUser_IdOrderByCreatedAtDesc(userId)
                .stream()
                .map(NotificationResponse::from)
                .toList();
    }

    @Transactional
    public NotificationResponse markRead(Long notificationId, Long userId) {

        userAccessService.requireUser(userId);

        Notification notification = notificationRepository
                .findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Notification with ID " + notificationId + " does not exist"));

        if (!notification.getUser().getId().equals(userId)) {
            throw new ForbiddenActionException(
                    "This notification belongs to another user");
        }

        notification.setRead(true);

        return NotificationResponse.from(
                notificationRepository.save(notification));
    }

    @Transactional(readOnly = true)
    public Map<String, Long> getUnreadCount(Long userId) {

        userAccessService.requireUser(userId);

        long count = notificationRepository
                .countByUserIdAndReadFalse(userId);

        return Map.of("count", count);
    }

    /** Returns the count of unread notifications for the user (for the bell badge). */
    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        userAccessService.requireUser(userId);
        return notificationRepository.countByUser_IdAndReadFalse(userId);
    }
}