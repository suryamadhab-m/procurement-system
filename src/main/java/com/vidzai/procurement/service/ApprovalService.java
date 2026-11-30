package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.ApprovalStepResponse;
import com.vidzai.procurement.dto.PendingApprovalResponse;
import com.vidzai.procurement.entity.ApprovalStep;
import com.vidzai.procurement.entity.StepStatus;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.ApprovalStepRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * What the approval endpoints use.
 * - pendingFor / history: read approval steps and convert them to DTOs.
 * - approve / reject / returnForChanges: call ApprovalEngineService (all rules live there)
 *   and convert the result inside the same transaction.
 */
@Service
public class ApprovalService {

    private final ApprovalStepRepository stepRepository;
    private final PurchaseRequisitionRepository requisitionRepository;
    private final ApprovalEngineService approvalEngineService;
    private final UserAccessService userAccessService;

    public ApprovalService(ApprovalStepRepository stepRepository,
                           PurchaseRequisitionRepository requisitionRepository,
                           ApprovalEngineService approvalEngineService,
                           UserAccessService userAccessService) {
        this.stepRepository = stepRepository;
        this.requisitionRepository = requisitionRepository;
        this.approvalEngineService = approvalEngineService;
        this.userAccessService = userAccessService;
    }

    /**
     * The approver's queue: PENDING steps where the user has the step's role,
     * the step is assigned to them (or to nobody), and it is not their own requisition.
     * Oldest deadline first.
     */
    @Transactional(readOnly = true)
    public List<PendingApprovalResponse> pendingFor(Long userId) {
        User user = userAccessService.requireUser(userId);
        return stepRepository.findByStatusOrderByDueAtAsc(StepStatus.PENDING).stream()
                .filter(step -> user.hasRole(step.getApproverRole().getName()))
                .filter(step -> step.getAssignedTo() == null || step.getAssignedTo().getId().equals(userId))
                .filter(step -> !step.getRequisition().getRequester().getId().equals(userId))
                .map(PendingApprovalResponse::from)
                .toList();
    }

    /** All approval levels of one requisition, L1 first. 404 if the requisition does not exist. */
    @Transactional(readOnly = true)
    public List<ApprovalStepResponse> history(Long requisitionId) {
        if (!requisitionRepository.existsById(requisitionId)) {
            throw new ResourceNotFoundException("Requisition with ID " + requisitionId + " does not exist");
        }
        return stepRepository.findByRequisition_IdOrderByApprovalLevelAsc(requisitionId).stream()
                .map(ApprovalStepResponse::from)
                .toList();
    }

    @Transactional
    public ApprovalStepResponse approve(Long stepId, Long userId, String comments) {
        ApprovalStep step = approvalEngineService.approve(stepId, userId, comments);
        return ApprovalStepResponse.from(step);
    }

    @Transactional
    public ApprovalStepResponse reject(Long stepId, Long userId, String comments) {
        ApprovalStep step = approvalEngineService.reject(stepId, userId, comments);
        return ApprovalStepResponse.from(step);
    }

    @Transactional
    public ApprovalStepResponse returnForChanges(Long stepId, Long userId, String comments) {
        ApprovalStep step = approvalEngineService.returnForChanges(stepId, userId, comments);
        return ApprovalStepResponse.from(step);
    }
}