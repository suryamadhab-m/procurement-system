package com.vidzai.procurement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Goods rejected at inspection after delivery and sent back to the supplier. */
@Entity
@Table(name = "goods_returns")
@Getter
@Setter
@NoArgsConstructor
public class GoodsReturn {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "return_number", nullable = false, unique = true, length = 30)
    private String returnNumber;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "po_id", nullable = false)
    private PurchaseOrder purchaseOrder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "po_item_id", nullable = false)
    private PoItem item;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal quantity;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ReturnReason reason;

    @Column(length = 500)
    private String details;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReturnStatus status = ReturnStatus.REQUESTED;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private ReturnResolution resolution;

    @Column(name = "supplier_note", length = 500)
    private String supplierNote;

    @Column(name = "closing_note", length = 500)
    private String closingNote;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "raised_by", nullable = false)
    private User raisedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "closed_by")
    private User closedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    /**
     * True while this return holds back the item's value from invoicing:
     * - while the supplier has not answered, or the return is disputed and not settled yet;
     * - for good when the supplier issues a credit note.
     * A replacement does not hold value: when the supplier accepts it, the returned quantity is taken
     * off the received quantity instead, so the item counts as "still to deliver" again.
     * A closed dispute (decided for the supplier) releases it.
     */
    public boolean holdsValue() {
        if (resolution == ReturnResolution.CREDIT_NOTE) {
            return true;
        }
        return status == ReturnStatus.REQUESTED || status == ReturnStatus.DISPUTED;
    }

    /** An accepted replacement whose goods have not all arrived yet. */
    public boolean isReplacementDue() {
        return status == ReturnStatus.ACCEPTED && resolution == ReturnResolution.REPLACEMENT;
    }

    public boolean isOpen() {
        return status != ReturnStatus.CLOSED;
    }
}
