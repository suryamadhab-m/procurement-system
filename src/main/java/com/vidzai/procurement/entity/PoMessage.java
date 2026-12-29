package com.vidzai.procurement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** One chat message on a purchase order, between the procurement team and the supplier. */
@Entity
@Table(name = "po_messages")
@Getter
@Setter
@NoArgsConstructor
public class PoMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "po_id", nullable = false)
    private PurchaseOrder purchaseOrder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id", nullable = false)
    private User sender;

    @Column(name = "from_supplier", nullable = false)
    private boolean fromSupplier;

    @Column(nullable = false, length = 1000)
    private String body;

    @Column(name = "read_by_company", nullable = false)
    private boolean readByCompany;

    @Column(name = "read_by_supplier", nullable = false)
    private boolean readBySupplier;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
