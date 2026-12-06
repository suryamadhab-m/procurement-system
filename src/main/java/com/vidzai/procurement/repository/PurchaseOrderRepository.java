package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.PoStatus;
import com.vidzai.procurement.entity.PurchaseOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {

    Optional<PurchaseOrder> findByPoNumber(String poNumber);

    List<PurchaseOrder> findAllByOrderByCreatedAtDesc();

    List<PurchaseOrder> findByStatusOrderByCreatedAtDesc(PoStatus status);

    /** Used to build the next number, e.g. PO-2026-00007. */
    long countByPoNumberStartingWith(String prefix);

    /** True if this requisition already has a PO that is not CANCELLED (one open PO per requisition). */
    boolean existsByRequisition_IdAndStatusNot(Long requisitionId, PoStatus status);
}