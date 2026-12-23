package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.NotificationResponse;
import com.vidzai.procurement.service.NotificationInboxService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
// import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@Tag(name = "Notifications", description = "A user's own in-app notifications")
public class NotificationController {

    private final NotificationInboxService notificationInboxService;

    public NotificationController(NotificationInboxService notificationInboxService) {
        this.notificationInboxService = notificationInboxService;
    }

    @GetMapping
    @Operation(summary = "My notifications, newest first (uses X-User-Id)")
    public ResponseEntity<ApiResponse<List<NotificationResponse>>> mine(@RequestHeader("X-User-Id") Long userId) {
        List<NotificationResponse> list = notificationInboxService.myNotifications(userId);
        return ResponseEntity.ok(ApiResponse.success(list.size() + " notification(s) found", list));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Get unread notification count for the current user (uses X-User-Id)")
    public ResponseEntity<ApiResponse<Map<String, Long>>> unreadCount(@RequestHeader("X-User-Id") Long userId) {
        long count = notificationInboxService.unreadCount(userId);
        return ResponseEntity.ok(ApiResponse.success("Unread count retrieved", Collections.singletonMap("count", count)));
    }

    @PatchMapping("/{id}/read")
    @Operation(summary = "Mark one of my notifications as read (403 if it belongs to someone else)")
    public ResponseEntity<ApiResponse<NotificationResponse>> markRead(@RequestHeader("X-User-Id") Long userId,
                                                                      @PathVariable("id") Long id) {
        return ResponseEntity.ok(ApiResponse.success("Notification marked as read",
                notificationInboxService.markRead(id, userId)));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Get unread notification count for current user")
    public ResponseEntity<ApiResponse<java.util.Map<String, Long>>> getUnreadCount(@RequestHeader("X-User-Id") Long userId) {
        java.util.Map<String, Long> response = notificationInboxService.getUnreadCount(userId);
        return ResponseEntity.ok(ApiResponse.success("Unread count fetched", response));
    }
}