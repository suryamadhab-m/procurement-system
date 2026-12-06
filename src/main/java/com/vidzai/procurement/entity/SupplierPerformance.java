package com.vidzai.procurement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * A supplier's rating for one delivered purchase order (scores 1 to 5).
 * Maps the "supplier_performance" table. One rating per PO.
 */
@Entity
@Table(name = "supplier_performance")
@Getter
@Setter
@NoArgsConstructor
public class SupplierPerformance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    /** The PO being rated. The database allows only one rating per PO. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "po_id", nullable = false, unique = true)
    private PurchaseOrder purchaseOrder;

    /** Was it delivered on time? 1 to 5. */
    @Column(name = "on_time_score", nullable = false)
    private Integer onTimeScore;

    /** Quality of the goods. 1 to 5. */
    @Column(name = "quality_score", nullable = false)
    private Integer qualityScore;

    /** Was the price fair? 1 to 5. */
    @Column(name = "price_score", nullable = false)
    private Integer priceScore;

    /** Average of the three scores, e.g. 4.33. */
    @Column(name = "overall_score", nullable = false, precision = 3, scale = 2)
    private BigDecimal overallScore;

    @Column(length = 500)
    private String remarks;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "evaluated_by", nullable = false)
    private User evaluatedBy;

    @Column(name = "evaluated_at", nullable = false, updatable = false)
    private LocalDateTime evaluatedAt;

    @PrePersist
    protected void onCreate() {
        evaluatedAt = LocalDateTime.now();
    }
}