package com.vidzai.procurement.dto;

import com.vidzai.procurement.entity.ApprovalStep;
import com.vidzai.procurement.entity.PurchaseRequisition;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** One item in GET /api/approvals/pending - what the approver needs to decide. */
@Getter
@Setter
@NoArgsConstructor
public class PendingApprovalResponse {

    private Long stepId;
    private Long requisitionId;
    private String prNumber;
    private String title;
    private String requesterName;
    private String department;
    private BigDecimal totalAmount;
    private String priority;
    private Integer approvalLevel;
    private String approverRole;
    private LocalDateTime dueAt;
    private boolean overdue;
    private boolean escalated;      // deadline passed and sent to Admin
    private boolean escalatedToMe;  // the viewer is the Admin it was escalated to
    private String onBehalfOf;      // the viewer covers this for a colleague on leave

    public static PendingApprovalResponse from(ApprovalStep step) {
        PurchaseRequisition pr = step.getRequisition();
        PendingApprovalResponse r = new PendingApprovalResponse();
        r.setStepId(step.getId());
        r.setRequisitionId(pr.getId());
        r.setPrNumber(pr.getPrNumber());
        r.setTitle(pr.getTitle());
        r.setRequesterName(pr.getRequester().getFullName());
        r.setDepartment(pr.getDepartment().getName());
        r.setTotalAmount(pr.getTotalAmount());
        r.setPriority(pr.getPriority().name());
        r.setApprovalLevel(step.getApprovalLevel());
        r.setApproverRole(step.getApproverRole().getName());
        r.setDueAt(step.getDueAt());
        r.setOverdue(step.isOverdue());
        return r;
    }
}