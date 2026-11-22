package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.RequisitionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PurchaseRequisitionRepository extends JpaRepository<PurchaseRequisition, Long> {

    Optional<PurchaseRequisition> findByPrNumber(String prNumber);

    List<PurchaseRequisition> findByStatusOrderByCreatedAtDesc(RequisitionStatus status);

    /** An employee's own requisitions. */
    List<PurchaseRequisition> findByRequester_IdOrderByCreatedAtDesc(Long requesterId);

    /** A manager's department view. */
    List<PurchaseRequisition> findByDepartment_IdOrderByCreatedAtDesc(Long departmentId);

    List<PurchaseRequisition> findAllByOrderByCreatedAtDesc();

    /** Used to build the next number, e.g. PR-2026-00007. */
    long countByPrNumberStartingWith(String prefix);
}