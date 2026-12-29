package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository
        extends JpaRepository<Notification, Long> {

    // Retained original method name for AuditNotificationServiceTest
    List<Notification> findByUser_IdOrderByCreatedAtDesc(Long userId);

    /** True if this exact notice was already sent (used so a "due soon" reminder goes out only once). */
    boolean existsByTypeAndReferenceIdAndTitle(String type, Long referenceId, String title);

    // Used by the unread notification count endpoint
    long countByUserIdAndReadFalse(Long userId);

    /** Unread notifications of a user whose type starts with one of three prefixes (menu badges). */
    @Query("select count(n) from Notification n where n.user.id = :userId and n.read = false "
            + "and (n.type like :p1 or n.type like :p2 or n.type like :p3)")
    long countUnreadByTypes(@Param("userId") Long userId,
                            @Param("p1") String p1,
                            @Param("p2") String p2,
                            @Param("p3") String p3);

    /** Marks those notifications as read (when the user opens the matching page). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Notification n set n.read = true where n.user.id = :userId and n.read = false "
            + "and (n.type like :p1 or n.type like :p2 or n.type like :p3)")
    int markReadByTypes(@Param("userId") Long userId,
                        @Param("p1") String p1,
                        @Param("p2") String p2,
                        @Param("p3") String p3);
}
