package com.vidzai.procurement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * An employee's formal request to buy something. Maps the "purchase_requisitions" table.
 * Flow: DRAFT -> PENDING_MANAGER -> PENDING_PROCUREMENT -> (PENDING_FINANCE) -> APPROVED
 */
@Entity
@Table(name = "purchase_requisitions")
@Getter
@Setter
@NoArgsConstructor
public class PurchaseRequisition {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Business number shown to users, e.g. PR-2026-00001. */
    @Column(name = "pr_number", nullable = false, unique = true, length = 30)
    private String prNumber;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String justification;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requester_id", nullable = false)
    private User requester;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(name = "total_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Priority priority = Priority.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RequisitionStatus status = RequisitionStatus.DRAFT;

    /** Level waiting for action (1, 2 or 3); null when not in approval. */
    @Column(name = "current_approval_level")
    private Integer currentApprovalLevel;

    @Column(name = "needed_by")
    private LocalDate neededBy;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    /** When it was approved, rejected or cancelled. */
    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "requisition", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<RequisitionItem> items = new ArrayList<>();

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    /** Adds an item and links it back to this requisition. */
    public void addItem(RequisitionItem item) {
        item.setRequisition(this);
        items.add(item);
    }

    /** Removes all items (used when the requester edits the list). */
    public void clearItems() {
        items.clear();
    }

    /** totalAmount = sum of every item's lineTotal. */
    public void recalculateTotal() {
        totalAmount = items.stream()
                .map(RequisitionItem::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}