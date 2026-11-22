package com.vidzai.procurement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;


/* An in_application message for one user. Maps the "notifications" table. */
@Entity 
@Table(name = "notifications")
@Getter 
@Setter 
@NoArgsConstructor 
public class Notification {
    @Id 
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne (fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /* APPROVAL_REQUIRED, REQUISITION_APPROVED */
    @Column (nullable = false, length = 40)
    private String type;

    @Column (nullable = false, length = 150)
    private String title;

    @Column (nullable = false, length = 500)
    private String message;

    // REQUISITION or PURCHASE_ORDER
    @Column (name = "reference_type", length = 30)
    private String referenceType;

    @Column(name = "reference_id")
    private Long referenceId;

    // Column is_read. Getter is isRead().
    @Column (name = "is_read", nullable = false)
    private boolean read = false;

    @Column (name = "email_sent", nullable = false)
    private boolean emailSent = false;

    @Column (name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;
    
}
