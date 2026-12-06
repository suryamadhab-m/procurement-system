package com.vidzai.procurement.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import com.vidzai.procurement.entity.Notification;

public interface NotificationRepository extends JpaRepository<Notification, Long>{
    // One user's notifications, newest first.
    List<Notification> findByUser_IdOrderByCreatedAtDesc(Long userId);

    // Count of unread notifications for the bell badge
    long countByUser_IdAndReadFalse(Long userId);
}
