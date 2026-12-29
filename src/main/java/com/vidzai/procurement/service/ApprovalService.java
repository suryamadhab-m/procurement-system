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
import java.util.Objects;
import java.util.Optional;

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
     * The approver's queue: PENDING steps the user can act on (their role and assignment, a step escalated to
     * them, or a colleague's step they cover during leave), never their own requisition. Oldest deadline first.
     */
    @Transactional(readOnly = true)
    public List<PendingApprovalResponse> pendingFor(Long userId) {
        User user = userAccessService.requireUser(userId);
        return stepRepository.findByStatusOrderByDueAtAsc(StepStatus.PENDING).stream()
                .filter(step -> !step.getRequisition().getRequester().getId().equals(userId))
                .map(step -> {
                    boolean direct = approvalEngineService.canActDirectly(step, user);
                    boolean escalated = approvalEngineService.isEscalatedTo(step, user);
                    Optional<User> delegator = direct ? Optional.empty() : approvalEngineService.delegatorFor(step, user);
                    if (!direct && !escalated && delegator.isEmpty()) {
                        return null;
                    }
                    PendingApprovalResponse response = PendingApprovalResponse.from(step);
                    response.setEscalated(step.getEscalatedTo() != null);
                    response.setEscalatedToMe(escalated && !direct);
                    response.setOnBehalfOf(delegator.map(User::getFullName).orElse(null));
                    return response;
                })
                .filter(Objects::nonNull)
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