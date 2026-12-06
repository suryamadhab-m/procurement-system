package com.vidzai.procurement;

import com.vidzai.procurement.entity.AuditLog;
import com.vidzai.procurement.entity.Notification;
import com.vidzai.procurement.repository.AuditLogRepository;
import com.vidzai.procurement.repository.NotificationRepository;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.service.AuditLogService;
import com.vidzai.procurement.service.NotificationInboxService;
import com.vidzai.procurement.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Proves audit log and notifications are really saved to the database. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AuditNotificationServiceTest {

    @Autowired AuditLogService auditLogService;
    @Autowired NotificationService notificationService;
    @Autowired NotificationInboxService notificationInboxService;
    @Autowired AuditLogRepository auditLogRepository;
    @Autowired NotificationRepository notificationRepository;
    @Autowired UserRepository userRepository;

    private Long id(String employeeCode) {
        return userRepository.findByEmployeeCode(employeeCode).orElseThrow().getId();
    }

    @Test
    void logSavesOneAuditRow() {
        Long rahul = id("EMP-001");

        auditLogService.log("REQUISITION", 99L, "SUBMIT", rahul, "PR-2026-00099");

        List<AuditLog> rows = auditLogRepository.findByEntityTypeAndEntityIdOrderByCreatedAtDesc("REQUISITION", 99L);
                                                                                        
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getAction()).isEqualTo("SUBMIT");
        assertThat(rows.get(0).getPerformedBy()).isEqualTo(rahul);
        assertThat(rows.get(0).getNewValue()).isEqualTo("PR-2026-00099");
    }

    @Test
    void notifyUserSavesAnUnreadNotification() {
        Long rahul = id("EMP-001");

        notificationService.notifyUser(rahul, "REQUISITION_APPROVED", "Approved", "Your requisition was approved", 12L);

        List<Notification> list = notificationRepository.findByUser_IdOrderByCreatedAtDesc(rahul);
        assertThat(list).hasSize(1);
        assertThat(list.get(0).getType()).isEqualTo("REQUISITION_APPROVED");
        assertThat(list.get(0).getReferenceType()).isEqualTo("REQUISITION");
        assertThat(list.get(0).getReferenceId()).isEqualTo(12L);
        assertThat(list.get(0).isRead()).isFalse();
    }

    @Test
    void notifyRoleReachesEveryUserWithThatRole() {
        Long neha = id("FIN-001");   // the only FINANCE user in the sample data

        notificationService.notifyRole("FINANCE", "APPROVAL_REQUIRED", "Level 3", "Please approve", 12L);

        assertThat(notificationRepository.findByUser_IdOrderByCreatedAtDesc(neha)).hasSize(1);
    }

    @Test
    void unreadCountReturnsCorrectNumber() {
        Long rahul = id("EMP-001");

        // Create 3 notifications, 2 unread and 1 read
        notificationService.notifyUser(rahul, "REQUISITION_APPROVED", "Approved 1", "Your requisition was approved", 12L);
        notificationService.notifyUser(rahul, "REQUISITION_APPROVED", "Approved 2", "Your requisition was approved", 13L);
        Notification readNotif = new Notification();
        readNotif.setUser(userRepository.getReferenceById(rahul));
        readNotif.setType("REQUISITION_APPROVED");
        readNotif.setTitle("Approved 3");
        readNotif.setMessage("Your requisition was approved");
        readNotif.setRead(true);
        notificationRepository.save(readNotif);

        long unreadCount = notificationInboxService.unreadCount(rahul);

        assertThat(unreadCount).isEqualTo(2);
    }
}