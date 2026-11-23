package com.vidzai.procurement.dto;

import com.vidzai.procurement.entity.AuditLog;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** One line of history returned by GET /api/audit-logs. */
@Getter
@Setter
@NoArgsConstructor
public class AuditLogResponse {

    private Long id;
    private String entityType;
    private Long entityId;
    private String action;
    private Long performedBy;
    private String performedByName;
    private String oldValue;
    private String details;
    private LocalDateTime createdAt;

    public static AuditLogResponse from(AuditLog a, String performedByName) {
        AuditLogResponse r = new AuditLogResponse();
        r.setId(a.getId());
        r.setEntityType(a.getEntityType());
        r.setEntityId(a.getEntityId());
        r.setAction(a.getAction());
        r.setPerformedBy(a.getPerformedBy());
        r.setPerformedByName(performedByName);
        r.setOldValue(a.getOldValue());
        r.setDetails(a.getNewValue());
        r.setCreatedAt(a.getCreatedAt());
        return r;
    }
}