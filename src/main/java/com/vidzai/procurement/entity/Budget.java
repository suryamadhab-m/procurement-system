package com.vidzai.procurement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Yearly budget of one department. Maps the "budgets" table.
 * available = allocated - committed - consumed
 */
@Entity
@Table(name = "budgets")
@Getter
@Setter
@NoArgsConstructor
public class Budget {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    /** Indian financial year, e.g. "2026-27" (April to March). */
    @Column(name = "fiscal_year", nullable = false, length = 9)
    private String fiscalYear;

    @Column(name = "allocated_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal allocatedAmount;

    /** Money reserved by approved requisitions / open purchase orders. */
    @Column(name = "committed_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal committedAmount = BigDecimal.ZERO;

    /** Money already spent on delivered and closed purchase orders. */
    @Column(name = "consumed_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal consumedAmount = BigDecimal.ZERO;

    public BigDecimal getAvailableAmount() {
        return allocatedAmount.subtract(committedAmount).subtract(consumedAmount);
    }
}