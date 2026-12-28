package com.vidzai.procurement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** A supplier asking to end its partnership with the company (Milestone 5). */
@Entity
@Table(name = "supplier_exit_requests")
@Getter
@Setter
@NoArgsConstructor
public class SupplierExitRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;

    @Column(name = "requested_by", nullable = false)
    private Long requestedBy;

    @Column(nullable = false, length = 500)
    private String reason;

    @Column(name = "last_working_date", nullable = false)
    private LocalDate lastWorkingDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ExitRequestStatus status = ExitRequestStatus.PENDING;

    @Column(name = "decided_by")
    private Long decidedBy;

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @Column(name = "decision_note", length = 500)
    private String decisionNote;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
