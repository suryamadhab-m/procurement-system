package com.vidzai.procurement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * An official order sent to a supplier, made from an APPROVED requisition.
 * Maps the "purchase_orders" table.
 * Flow: CREATED -> SENT -> CONFIRMED -> PARTIALLY_DELIVERED -> DELIVERED -> CLOSED
 *       (CANCELLED is allowed before delivery)
 */
@Entity
@Table(name = "purchase_orders")
@Getter
@Setter
@NoArgsConstructor
public class PurchaseOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Business number shown to users, e.g. PO-2026-00001. */
    @Column(name = "po_number", nullable = false, unique = true, length = 30)
    private String poNumber;

    /** The approved requisition this PO was made from. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requisition_id", nullable = false)
    private PurchaseRequisition requisition;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    /** The procurement officer who created the PO. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(name = "order_date", nullable = false)
    private LocalDate orderDate;

    @Column(name = "expected_delivery_date")
    private LocalDate expectedDeliveryDate;

    /** Sum of line totals, before tax. */
    @Column(name = "sub_total", nullable = false, precision = 15, scale = 2)
    private BigDecimal subTotal = BigDecimal.ZERO;

    /** Sum of GST on every line. */
    @Column(name = "tax_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal taxAmount = BigDecimal.ZERO;

    /** subTotal + taxAmount. */
    @Column(name = "grand_total", nullable = false, precision = 15, scale = 2)
    private BigDecimal grandTotal = BigDecimal.ZERO;

    @Column(nullable = false, length = 3)
    private String currency = "INR";

    @Column(name = "payment_terms", length = 50)
    private String paymentTerms;

    @Column(name = "delivery_address", length = 255)
    private String deliveryAddress;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PoStatus status = PoStatus.CREATED;

    @Column(name = "supplier_confirmed_at")
    private LocalDateTime supplierConfirmedAt;

    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "purchaseOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PoItem> items = new ArrayList<>();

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

    /** Adds an item and links it back to this purchase order. */
    public void addItem(PoItem item) {
        item.setPurchaseOrder(this);
        items.add(item);
    }

    /**
     * subTotal = sum of line totals, taxAmount = sum of each line's GST,
     * grandTotal = subTotal + taxAmount. All rounded to 2 decimals.
     */
    public void recalculateTotals() {
        BigDecimal sub = BigDecimal.ZERO;
        BigDecimal tax = BigDecimal.ZERO;
        for (PoItem item : items) {
            sub = sub.add(item.getLineTotal());
            tax = tax.add(item.getTaxAmount());
        }
        subTotal = sub.setScale(2, RoundingMode.HALF_UP);
        taxAmount = tax.setScale(2, RoundingMode.HALF_UP);
        grandTotal = subTotal.add(taxAmount);
    }
}