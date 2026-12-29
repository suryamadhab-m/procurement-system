package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.PoStatus;
import com.vidzai.procurement.entity.PurchaseOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {

    Optional<PurchaseOrder> findByPoNumber(String poNumber);

    List<PurchaseOrder> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"requisition", "supplier", "createdBy", "items"})
    List<PurchaseOrder> findBySupplier_IdOrderByCreatedAtDesc(Long supplierId);

    @EntityGraph(attributePaths = {"requisition", "supplier", "createdBy", "items"})
    Optional<PurchaseOrder> findByIdAndSupplier_Id(Long id, Long supplierId);

    List<PurchaseOrder> findByStatusOrderByCreatedAtDesc(PoStatus status);

    /** For the supplier's menu badge: orders sent to them and not yet accepted. */
    long countBySupplier_IdAndStatus(Long supplierId, PoStatus status);

    /** Open orders of a supplier, e.g. before it may end the partnership. */
    long countBySupplier_IdAndStatusIn(Long supplierId, java.util.Collection<PoStatus> statuses);

    /** Used to build the next number, e.g. PO-2026-00007. */
    long countByPoNumberStartingWith(String prefix);

    /** True if this requisition already has a PO that is not CANCELLED (one open PO per requisition). */
    boolean existsByRequisition_IdAndStatusNot(Long requisitionId, PoStatus status);

    List<PurchaseOrder> findByRequisition_IdOrderByCreatedAtDesc(Long requisitionId);

    @EntityGraph(attributePaths = {"requisition.department", "requisition.category", "supplier"})
    @Query("select po from PurchaseOrder po "
            + "where po.status <> :excludedStatus and po.orderDate between :fromDate and :toDate")
    List<PurchaseOrder> findForSpendReport(
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("excludedStatus") PoStatus excludedStatus);
}