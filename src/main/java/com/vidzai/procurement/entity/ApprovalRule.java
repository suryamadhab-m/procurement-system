package com.vidzai.procurement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Decides which approval levels a requisition needs. Maps the "approval_rules" table.
 * A rule applies when minAmount <= total <= maxAmount (maxAmount null = no limit)
 * and its department / category is null (= all) or matches the requisition.
 */
@Entity
@Table(name = "approval_rules")
@Getter
@Setter
@NoArgsConstructor
public class ApprovalRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_name", nullable = false, unique = true, length = 100)
    private String ruleName;

    /** Null = applies to all departments. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    /** Null = applies to all categories. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @Column(name = "min_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal minAmount = BigDecimal.ZERO;

    /** Null = no upper limit. */
    @Column(name = "max_amount", precision = 15, scale = 2)
    private BigDecimal maxAmount;

    /** 1 = Manager, 2 = Procurement, 3 = Finance. */
    @Column(name = "approval_level", nullable = false)
    private Integer approvalLevel;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "approver_role_id", nullable = false)
    private Role approverRole;

    /** Hours the approver has before the step is overdue. */
    @Column(name = "sla_hours", nullable = false)
    private Integer slaHours = 48;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;
}