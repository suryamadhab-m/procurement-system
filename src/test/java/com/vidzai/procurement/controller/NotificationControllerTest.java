package com.vidzai.procurement.controller;

import com.vidzai.procurement.TestTokens;
import com.vidzai.procurement.entity.Notification;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.repository.NotificationRepository;
import com.vidzai.procurement.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class NotificationControllerTest {

    @Autowired
    private TestTokens tokens;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private UserRepository userRepository;

    private Notification createNotification(
            User user, String title, String message, boolean isRead) {

        Notification notification = new Notification();

        notification.setUser(user);
        notification.setType("TEST_NOTIFICATION");
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setReferenceType("REQUISITION");
        notification.setReferenceId(1L);
        notification.setRead(isRead);
        notification.setEmailSent(false);

        return notificationRepository.save(notification);
    }

    @Test
    void getUnreadCountReturnsCount() throws Exception {

        // Given
        User user = userRepository
                .findByEmployeeCode("EMP-001")
                .orElseThrow();

        Long userId = user.getId();

        createNotification(user, "Unread 1", "Unread message 1", false);
        createNotification(user, "Unread 2", "Unread message 2", false);
        createNotification(user, "Read one", "Read message", true);

        // When / Then
        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", tokens.bearer(userId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.count").value(2));
    }

    @Test
    void getUnreadCountReturnsZeroWhenNone() throws Exception {

        // Given
        User user = userRepository
                .findByEmployeeCode("EMP-001")
                .orElseThrow();

        Long userId = user.getId();

        // When / Then
        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", tokens.bearer(userId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.count").value(0));
    }
}