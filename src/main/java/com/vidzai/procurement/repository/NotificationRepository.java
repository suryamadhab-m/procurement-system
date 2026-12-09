
package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository
        extends JpaRepository<Notification, Long> {

    // Retained original method name for AuditNotificationServiceTest
    List<Notification> findByUser_IdOrderByCreatedAtDesc(Long userId);

    // Used by the unread notification count endpoint
    long countByUserIdAndReadFalse(Long userId);
}
