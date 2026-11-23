package com.vidzai.procurement.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.vidzai.procurement.entity.Notification;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** One notification returned by GET /api/notifications. */
@Getter
@Setter
@NoArgsConstructor
public class NotificationResponse {

    private Long id;
    private String type;
    private String title;
    private String message;
    private String referenceType;
    private Long referenceId;
    private LocalDateTime createdAt;

    @JsonProperty("isRead")
    private boolean read;

    public static NotificationResponse from(Notification n) {
        NotificationResponse r = new NotificationResponse();
        r.setId(n.getId());
        r.setType(n.getType());
        r.setTitle(n.getTitle());
        r.setMessage(n.getMessage());
        r.setReferenceType(n.getReferenceType());
        r.setReferenceId(n.getReferenceId());
        r.setCreatedAt(n.getCreatedAt());
        r.setRead(n.isRead());
        return r;
    }
}