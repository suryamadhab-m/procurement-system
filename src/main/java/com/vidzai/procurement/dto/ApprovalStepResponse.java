package com.vidzai.procurement.dto;

import com.vidzai.procurement.entity.ApprovalStep;
import com.vidzai.procurement.entity.PurchaseRequisition;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * One approval level of a requisition.
 * Used by GET /api/requisitions/{id}/approval-history and returned after approve / reject / return,
 * together with the requisition's new status (e.g. PENDING_PROCUREMENT or APPROVED).
 */
@Getter
@Setter
@NoArgsConstructor
public class ApprovalStepResponse {

    private Long stepId;
    private Long requisitionId;
    private String prNumber;
    private Integer approvalLevel;
    private String approverRole;
    private String status;
    private String assignedToName;
    private String actedByName;
    private LocalDateTime actedAt;
    private String comments;
    private LocalDateTime dueAt;
    private boolean overdue;
    private String requisitionStatus;
    private Integer currentApprovalLevel;

    public static ApprovalStepResponse from(ApprovalStep step) {
        PurchaseRequisition pr = step.getRequisition();
        ApprovalStepResponse r = new ApprovalStepResponse();
        r.setStepId(step.getId());
        r.setRequisitionId(pr.getId());
        r.setPrNumber(pr.getPrNumber());
        r.setApprovalLevel(step.getApprovalLevel());
        r.setApproverRole(step.getApproverRole().getName());
        r.setStatus(step.getStatus().name());
        r.setAssignedToName(step.getAssignedTo() != null ? step.getAssignedTo().getFullName() : null);
        r.setActedByName(step.getActedBy() != null ? step.getActedBy().getFullName() : null);
        r.setActedAt(step.getActedAt());
        r.setComments(step.getComments());
        r.setDueAt(step.getDueAt());
        r.setOverdue(step.isOverdue());
        r.setRequisitionStatus(pr.getStatus().name());
        r.setCurrentApprovalLevel(pr.getCurrentApprovalLevel());
        return r;
    }
}