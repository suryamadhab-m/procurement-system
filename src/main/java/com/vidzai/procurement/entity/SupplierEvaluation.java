package com.vidzai.procurement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "supplier_evaluations")
@Getter
@Setter
public class SupplierEvaluation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "purchase_order_id", nullable = false)
    private PurchaseOrder purchaseOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    private Integer onTimeScore;

    private Integer qualityScore;

    private Integer priceScore;

    private BigDecimal overallScore;

    @Column(length = 500)
    private String remarks;

    private LocalDateTime evaluatedAt = LocalDateTime.now();
}