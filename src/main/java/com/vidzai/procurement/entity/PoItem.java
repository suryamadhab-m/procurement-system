package com.vidzai.procurement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** One line of a purchase order, e.g. "Laptop x 5 @ 48,500 + 18% GST". Maps the "po_items" table. */
@Entity
@Table(name = "po_items")
@Getter
@Setter
@NoArgsConstructor
public class PoItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "po_id", nullable = false)
    private PurchaseOrder purchaseOrder;

    /** The requisition line this item came from (can be empty). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requisition_item_id")
    private RequisitionItem requisitionItem;

    @Column(name = "item_name", nullable = false, length = 150)
    private String itemName;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal quantity;

    @Column(nullable = false, length = 20)
    private String unit = "NOS";

    @Column(name = "unit_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPrice;

    /** GST percent for this line, e.g. 18.00. */
    @Column(name = "tax_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal taxPercent = new BigDecimal("18.00");

    /** quantity x unitPrice, BEFORE tax. Calculated by the server. */
    @Column(name = "line_total", nullable = false, precision = 15, scale = 2)
    private BigDecimal lineTotal;

    /** How many have arrived so far. Drives PARTIALLY_DELIVERED / DELIVERED. */
    @Column(name = "received_quantity", nullable = false, precision = 12, scale = 2)
    private BigDecimal receivedQuantity = BigDecimal.ZERO;

    /** Sets lineTotal from quantity and unit price. Call before saving. */
    public void calculateLineTotal() {
        lineTotal = quantity.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);
    }

    /** GST for this line = lineTotal x taxPercent / 100. Not stored; used for the PO totals. */
    public BigDecimal getTaxAmount() {
        return lineTotal.multiply(taxPercent)
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
    }
}