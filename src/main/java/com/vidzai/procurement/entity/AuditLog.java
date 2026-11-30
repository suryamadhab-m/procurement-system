package com.vidzai.procurement.entity;

import java.time.LocalDateTime;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/* One permanent record of "who did what and when". Maps the "audit_logs" table.
    Rows are only ever inserted, never edited.
*/

@Entity 
@Table (name = "audit_logs")
@Getter 
@Setter 
@NoArgsConstructor 
public class AuditLog {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /* SUPPLIER, REQUISITION, USER .. */
    @Column (name = "entity_type", nullable = false, length = 50) 
    private String entityType;

    @Column (name = "entity_id", nullable = false)
        private Long entityId;
    

    /* CREATE, SUBMIT, APPROVE_L1 .. */
    @Column (nullable = false, length = 30)
    private String action;

    /* ID of the user who did it (plain number, like Supplier.registeredBy) */
    @Column (name = "performed_by")
    private Long performedBy;
    
    @Column (name = "old_value", columnDefinition = "TEXT")
    private String oldValue;

    /* The "details" text passed to AuditLogService.log(...) is stored here */
    @Column (name = "new_value", columnDefinition = "TEXT")
    private String newValue;

    @Column (name = "ip_address", length = 45)
    private String ipAddress;

    @Column (name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;    
}
