package com.vidzai.procurement.service;

import com.vidzai.procurement.entity.ApprovalStep;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import org.springframework.stereotype.Service;

/**
 * Multi-level approval workflow: builds approval steps on submit and moves a
 * requisition through L1 Manager -> L2 Procurement -> L3 Finance.
 * STUB: real logic arrives in feature/approval-engine (Surya).
 * Do NOT change the method signatures - RequisitionService and ApprovalController call them.
 */
@Service
public class ApprovalEngineService {

    /** Called by RequisitionService.submit(). Stub: just moves the requisition to the manager. */
    public void startApproval(PurchaseRequisition requisition) {
        requisition.setStatus(RequisitionStatus.PENDING_MANAGER);
        requisition.setCurrentApprovalLevel(1);
    }

    public ApprovalStep approve(Long stepId, Long userId, String comments) {
        throw notReady();
    }

    public ApprovalStep reject(Long stepId, Long userId, String comments) {
        throw notReady();
    }

    public ApprovalStep returnForChanges(Long stepId, Long userId, String comments) {
        throw notReady();
    }

    private InvalidRequestStateException notReady() {
        return new InvalidRequestStateException("Approval actions are not available yet - the approval engine is still being built.");
    }
}