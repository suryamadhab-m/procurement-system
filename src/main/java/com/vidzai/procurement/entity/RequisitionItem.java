package com.vidzai.procurement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** One line of a requisition, e.g. "Laptop x 5 @ 50,000". Maps the "requisition_items" table. */
@Entity
@Table(name = "requisition_items")
@Getter
@Setter
@NoArgsConstructor
public class RequisitionItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requisition_id", nullable = false)
    private PurchaseRequisition requisition;

    @Column(name = "item_name", nullable = false, length = 150)
    private String itemName;

    @Column(length = 500)
    private String specification;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal quantity;

    @Column(nullable = false, length = 20)
    private String unit = "NOS";

    @Column(name = "estimated_unit_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal estimatedUnitPrice;

    /** quantity x estimatedUnitPrice, calculated by the server. */
    @Column(name = "line_total", nullable = false, precision = 15, scale = 2)
    private BigDecimal lineTotal;

    /** Optional supplier the requester suggests; must be ACTIVE. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "preferred_supplier_id")
    private Supplier preferredSupplier;

    /** Sets lineTotal from quantity and price. Call before saving. */
    public void calculateLineTotal() {
        lineTotal = quantity.multiply(estimatedUnitPrice);
    }
}