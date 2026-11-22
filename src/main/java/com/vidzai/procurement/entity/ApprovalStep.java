package com.vidzai.procurement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * One approval level for one requisition. Maps the "approval_steps" table.
 * Only one row per (requisition, level) is allowed (uq_step_level).
 * Example for a Rs 2,50,000 requisition:
 *   L1 MANAGER             PENDING   (assigned to the requester's manager)
 *   L2 PROCUREMENT_OFFICER WAITING
 *   L3 FINANCE             WAITING
 */
@Entity
@Table(name = "approval_steps")
@Getter
@Setter
@NoArgsConstructor
public class ApprovalStep {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requisition_id", nullable = false)
    private PurchaseRequisition requisition;

    /** 1 = Manager, 2 = Procurement, 3 = Finance. */
    @Column(name = "approval_level", nullable = false)
    private Integer approvalLevel;

    /** Role that may act on this step. */
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "approver_role_id", nullable = false)
    private Role approverRole;

    /** Specific user who must act (e.g. the requester's manager); null = anyone with the role. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_to")
    private User assignedTo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StepStatus status = StepStatus.WAITING;

    /** Required when rejecting or returning (checked in the service). */
    @Column(length = 500)
    private String comments;

    /** Deadline: when the step became PENDING + the rule's SLA hours. */
    @Column(name = "due_at")
    private LocalDateTime dueAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "acted_by")
    private User actedBy;

    @Column(name = "acted_at")
    private LocalDateTime actedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "escalated_to")
    private User escalatedTo;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    /** True if the deadline has passed and nobody has acted yet. */
    public boolean isOverdue() {
        return status == StepStatus.PENDING && dueAt != null && dueAt.isBefore(LocalDateTime.now());
    }
}