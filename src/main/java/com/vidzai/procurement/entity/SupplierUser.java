package com.vidzai.procurement.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Links a user account to the supplier it belongs to (supplier portal login). Maps "supplier_users". */
@Entity
@Table(name = "supplier_users")
@Getter
@Setter
@NoArgsConstructor
public class SupplierUser {

    /** The user's id (one user belongs to at most one supplier). */
    @Id
    @Column(name = "user_id")
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "supplier_id", nullable = false)
    private Supplier supplier;
}