package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.ApprovalStep;
import com.vidzai.procurement.entity.StepStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ApprovalStepRepository extends JpaRepository<ApprovalStep, Long> {

    /** Approval history of one requisition, L1 first. */
    List<ApprovalStep> findByRequisition_IdOrderByApprovalLevelAsc(Long requisitionId);

    /** All steps waiting for someone (used for approver queues). */
    List<ApprovalStep> findByStatusOrderByDueAtAsc(StepStatus status);

    /** The next level that is still WAITING. */
    Optional<ApprovalStep> findFirstByRequisition_IdAndStatusOrderByApprovalLevelAsc(Long requisitionId, StepStatus status);

    /** Clears old steps before a RETURNED requisition is submitted again. */
    void deleteByRequisition_Id(Long requisitionId);
}