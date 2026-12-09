package com.vidzai.procurement.controller;

import com.vidzai.procurement.entity.Notification;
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
    private MockMvc mockMvc;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    void getUnreadCountReturnsCount() throws Exception {
        // Given - user EMP-001 (ID 6) exists from data.sql
        Long userId = userRepository.findByEmployeeCode("EMP-001").orElseThrow().getId();

        Notification n1 = new Notification();
        n1.setUser(userRepository.findById(userId).orElseThrow());
        n1.setMessage("Unread 1");
        n1.setRead(false);
        notificationRepository.save(n1);

        Notification n2 = new Notification();
        n2.setUser(userRepository.findById(userId).orElseThrow());
        n2.setMessage("Unread 2");
        n2.setRead(false);
        notificationRepository.save(n2);

        Notification n3 = new Notification();
        n3.setUser(userRepository.findById(userId).orElseThrow());
        n3.setMessage("Read one");
        n3.setRead(true);
        notificationRepository.save(n3);

        // When/Then
        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("X-User-Id", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.count").value(2));
    }

    @Test
    void getUnreadCountReturnsZeroWhenNone() throws Exception {
        Long userId = userRepository.findByEmployeeCode("EMP-001").orElseThrow().getId();

        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("X-User-Id", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.count").value(0));
    }
}