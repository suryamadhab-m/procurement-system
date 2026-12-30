package com.vidzai.procurement.service;

import com.vidzai.procurement.entity.*;
import com.vidzai.procurement.event.RequisitionApprovedEvent;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.ApprovalRuleRepository;
import com.vidzai.procurement.repository.ApprovalStepRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Multi-level approval workflow.
 *
 * On submit, startApproval() creates one approval step per level:
 *   L1 Manager      - every requisition (assigned to the requester's manager)
 *   L2 Procurement  - every requisition
 *   L3 Finance      - total >= Rs 1,00,000, OR the department budget is short
 * The first needed level becomes PENDING, later ones WAITING, unneeded ones SKIPPED.
 *
 * approve() moves to the next level, or finishes as APPROVED (budget committed).
 * On final approval it publishes RequisitionApprovedEvent (Milestone 4: automatic PO).
 * reject() and returnForChanges() need a comment and close the remaining levels.
 */
@Service
public class ApprovalEngineService {

    private static final int FINANCE_LEVEL = 3;
    private static final int DEFAULT_SLA_HOURS = 48;

    /** Requisition status while waiting at each level. */
    private static final Map<Integer, RequisitionStatus> STATUS_FOR_LEVEL = Map.of(
            1, RequisitionStatus.PENDING_MANAGER,
            2, RequisitionStatus.PENDING_PROCUREMENT,
            3, RequisitionStatus.PENDING_FINANCE);

    /** Statuses from which a requisition may (re)enter approval. */
    private static final Set<RequisitionStatus> STARTABLE =
            EnumSet.of(RequisitionStatus.DRAFT, RequisitionStatus.SUBMITTED, RequisitionStatus.RETURNED);

    private final ApprovalRuleRepository ruleRepository;
    private final ApprovalStepRepository stepRepository;
    private final UserAccessService userAccessService;
    private final BudgetService budgetService;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;
    private final ApplicationEventPublisher eventPublisher;          // Milestone 4
    private final DelegationService delegationService;               // approvals handed over during leave

    public ApprovalEngineService(ApprovalRuleRepository ruleRepository,
                                 ApprovalStepRepository stepRepository,
                                 UserAccessService userAccessService,
                                 BudgetService budgetService,
                                 AuditLogService auditLogService,
                                 NotificationService notificationService,
                                 ApplicationEventPublisher eventPublisher,
                                 DelegationService delegationService) {
        this.ruleRepository = ruleRepository;
        this.stepRepository = stepRepository;
        this.userAccessService = userAccessService;
        this.budgetService = budgetService;
        this.auditLogService = auditLogService;
        this.notificationService = notificationService;
        this.eventPublisher = eventPublisher;
        this.delegationService = delegationService;
    }

    // ------------------------------------------------------------------ start

    /**
     * Called by RequisitionService.submit(). The requisition must already be saved.
     * Builds the approval steps and sets the requisition's status and current level.
     */
    @Transactional
    public void startApproval(PurchaseRequisition requisition) {
        if (requisition.getId() == null) {
            throw new IllegalStateException("Save the requisition before starting approval");
        }
        if (!STARTABLE.contains(requisition.getStatus())) {
            throw new InvalidRequestStateException("Requisition " + requisition.getPrNumber() + " is "
                    + requisition.getStatus() + ". Only DRAFT or RETURNED requisitions can be submitted.");
        }

        // A RETURNED requisition already has steps; only one row per level is allowed,
        // so delete the old ones and write the delete to the database before inserting new ones.
        stepRepository.deleteByRequisition_Id(requisition.getId());
        stepRepository.flush();

        BigDecimal total = requisition.getTotalAmount();
        boolean budgetShort = total.compareTo(budgetService.available(requisition.getDepartment().getId())) > 0;

        // One step per level. If several rules share a level, the first rule that applies wins.
        Map<Integer, ApprovalStep> stepsByLevel = new TreeMap<>();
        Map<Integer, Integer> slaByLevel = new HashMap<>();
        for (ApprovalRule rule : ruleRepository.findByActiveTrueOrderByApprovalLevelAsc()) {
            int level = rule.getApprovalLevel();
            boolean applies = matchesScope(rule, requisition)
                    && (amountInRange(rule, total) || (level == FINANCE_LEVEL && budgetShort));

            ApprovalStep existing = stepsByLevel.get(level);
            if (existing != null && (existing.getStatus() == StepStatus.WAITING || !applies)) {
                continue;
            }
            ApprovalStep step = new ApprovalStep();
            step.setRequisition(requisition);
            step.setApprovalLevel(level);
            step.setApproverRole(rule.getApproverRole());
            step.setStatus(applies ? StepStatus.WAITING : StepStatus.SKIPPED);
            if (level == 1) {
                step.setAssignedTo(requisition.getRequester().getManager());
            }
            stepsByLevel.put(level, step);
            slaByLevel.put(level, rule.getSlaHours());
        }

        Optional<ApprovalStep> first = stepsByLevel.values().stream()
                .filter(s -> s.getStatus() == StepStatus.WAITING)
                .findFirst();
        if (first.isEmpty()) {
            throw new InvalidRequestStateException("No approval rule applies to " + requisition.getPrNumber()
                    + ". Ask an admin to check the approval rules.");
        }

        ApprovalStep firstStep = first.get();
        firstStep.setStatus(StepStatus.PENDING);
        firstStep.setDueAt(LocalDateTime.now().plusHours(slaByLevel.getOrDefault(firstStep.getApprovalLevel(), DEFAULT_SLA_HOURS)));
        stepRepository.saveAll(stepsByLevel.values());

        requisition.setStatus(STATUS_FOR_LEVEL.get(firstStep.getApprovalLevel()));
        requisition.setCurrentApprovalLevel(firstStep.getApprovalLevel());

        auditLogService.log("REQUISITION", requisition.getId(), "APPROVAL_STARTED", requisition.getRequester().getId(),
                "Levels: " + describeLevels(stepsByLevel.values()) + (budgetShort ? " (budget short, Finance required)" : ""));
        notifyApprover(firstStep, requisition);
    }

    // ------------------------------------------------------------------ decisions

    /** Approves this level; moves to the next level or finishes as APPROVED. */
    @Transactional
    public ApprovalStep approve(Long stepId, Long userId, String comments) {
        ApprovalStep step = loadPendingStep(stepId);
        User approver = checkCanAct(step, userId);
        PurchaseRequisition requisition = step.getRequisition();

        String note = actingNote(step, approver);
        step.setStatus(StepStatus.APPROVED);
        step.setComments(blankToNull(withNote(comments, note)));
        step.setActedBy(approver);
        step.setActedAt(LocalDateTime.now());
        stepRepository.saveAndFlush(step);
        auditLogService.log("REQUISITION", requisition.getId(), "APPROVE_L" + step.getApprovalLevel(), userId,
                withNote(comments, note));

        Optional<ApprovalStep> next = stepRepository.findFirstByRequisition_IdAndStatusOrderByApprovalLevelAsc(
                requisition.getId(), StepStatus.WAITING);
        if (next.isPresent()) {
            ApprovalStep nextStep = next.get();
            nextStep.setStatus(StepStatus.PENDING);
            nextStep.setDueAt(LocalDateTime.now().plusHours(slaHoursFor(nextStep.getApprovalLevel())));
            requisition.setStatus(STATUS_FOR_LEVEL.get(nextStep.getApprovalLevel()));
            requisition.setCurrentApprovalLevel(nextStep.getApprovalLevel());
            notifyApprover(nextStep, requisition);
        } else {
            requisition.setStatus(RequisitionStatus.APPROVED);
            requisition.setCurrentApprovalLevel(null);
            requisition.setClosedAt(LocalDateTime.now());
            budgetService.commit(requisition.getDepartment().getId(), requisition.getTotalAmount());
            auditLogService.log("REQUISITION", requisition.getId(), "APPROVED", userId,
                    "Budget committed: " + requisition.getTotalAmount());
            notificationService.notifyUser(requisition.getRequester().getId(), "REQUISITION_APPROVED",
                    "Approved: " + requisition.getPrNumber(),
                    "Your requisition \"" + requisition.getTitle() + "\" is fully approved.", requisition.getId());
            // Milestone 4: the automatic PO listens to this and runs after this transaction commits
            eventPublisher.publishEvent(new RequisitionApprovedEvent(requisition.getId(), userId));
        }
        return step;
    }

    /** Rejects the requisition at this level. Comments are required. */
    @Transactional
    public ApprovalStep reject(Long stepId, Long userId, String comments) {
        return close(stepId, userId, comments, StepStatus.REJECTED, RequisitionStatus.REJECTED);
    }

    /** Sends the requisition back to the requester for changes. Comments are required. */
    @Transactional
    public ApprovalStep returnForChanges(Long stepId, Long userId, String comments) {
        return close(stepId, userId, comments, StepStatus.RETURNED, RequisitionStatus.RETURNED);
    }

    private ApprovalStep close(Long stepId, Long userId, String comments,
                               StepStatus stepStatus, RequisitionStatus requisitionStatus) {
        String verb = stepStatus == StepStatus.REJECTED ? "reject" : "return";
        if (comments == null || comments.isBlank()) {
            throw new BadRequestException("Comments are required to " + verb + " a requisition.");
        }
        ApprovalStep step = loadPendingStep(stepId);
        User approver = checkCanAct(step, userId);
        PurchaseRequisition requisition = step.getRequisition();

        step.setStatus(stepStatus);
        step.setComments(withNote(comments.trim(), actingNote(step, approver)));
        step.setActedBy(approver);
        step.setActedAt(LocalDateTime.now());

        // Later levels are no longer needed.
        for (ApprovalStep other : stepRepository.findByRequisition_IdOrderByApprovalLevelAsc(requisition.getId())) {
            if (other.getStatus() == StepStatus.WAITING) {
                other.setStatus(StepStatus.SKIPPED);
            }
        }

        requisition.setStatus(requisitionStatus);
        requisition.setCurrentApprovalLevel(null);
        if (requisitionStatus == RequisitionStatus.REJECTED) {
            requisition.setClosedAt(LocalDateTime.now());
        }

        auditLogService.log("REQUISITION", requisition.getId(),
                stepStatus.name() + "_L" + step.getApprovalLevel(), userId, comments);
        notificationService.notifyUser(requisition.getRequester().getId(), "REQUISITION_" + requisitionStatus.name(),
                (requisitionStatus == RequisitionStatus.REJECTED ? "Rejected: " : "Returned for changes: ")
                        + requisition.getPrNumber(),
                approver.getFullName() + ": " + comments.trim(), requisition.getId());
        return step;
    }

    // ------------------------------------------------------------------ helpers

    private ApprovalStep loadPendingStep(Long stepId) {
        ApprovalStep step = stepRepository.findById(stepId)
                .orElseThrow(() -> new ResourceNotFoundException("Approval step with ID " + stepId + " does not exist"));
        if (step.getStatus() != StepStatus.PENDING) {
            throw new InvalidRequestStateException("Approval step " + stepId + " is " + step.getStatus()
                    + ". Only PENDING steps can be approved, rejected or returned.");
        }
        return step;
    }

    /**
     * The acting user, or 403. No self-approval. Allowed when the user has the step's role (and is the assigned
     * user if set), or the step was escalated to them, or an approver who could act handed their approvals to them.
     */
    private User checkCanAct(ApprovalStep step, Long userId) {
        User user = userAccessService.requireUser(userId);
        PurchaseRequisition requisition = step.getRequisition();
        if (requisition.getRequester().getId().equals(userId)) {
            throw new ForbiddenActionException("You cannot approve your own requisition.");
        }
        if (canActDirectly(step, user) || isEscalatedTo(step, user) || delegatorFor(step, user).isPresent()) {
            return user;
        }
        String roleName = step.getApproverRole().getName();
        if (!user.hasRole(roleName)) {
            throw new ForbiddenActionException("Level " + step.getApprovalLevel() + " needs the " + roleName + " role.");
        }
        if (step.getAssignedTo() != null && !step.getAssignedTo().getId().equals(userId)) {
            throw new ForbiddenActionException("This step is assigned to " + step.getAssignedTo().getFullName() + ".");
        }
        throw new ForbiddenActionException("Level 1 is approved by a Manager of the requester's own department.");
    }

    /** Has the step's role and, if the step is assigned, is that person. */
    public boolean canActDirectly(ApprovalStep step, User user) {
        if (!user.hasRole(step.getApproverRole().getName())) {
            return false;
        }
        if (step.getAssignedTo() != null) {
            return step.getAssignedTo().getId().equals(user.getId());
        }
        // Level 1 with no reporting manager set: only a Manager of the requester's own department may act
        if (step.getApprovalLevel() == 1) {
            return user.getDepartment() != null && step.getRequisition().getDepartment() != null
                    && user.getDepartment().getId().equals(step.getRequisition().getDepartment().getId());
        }
        return true;
    }

    public boolean isEscalatedTo(ApprovalStep step, User user) {
        return step.getEscalatedTo() != null && step.getEscalatedTo().getId().equals(user.getId());
    }

    /** The colleague whose approvals this user covers for this step, if any (never the requester). */
    public Optional<User> delegatorFor(ApprovalStep step, User user) {
        Long requesterId = step.getRequisition().getRequester().getId();
        return delegationService.activeDelegatorsFor(user.getId()).stream()
                .filter(from -> !from.getId().equals(requesterId))
                .filter(from -> canActDirectly(step, from))
                .findFirst();
    }

    /** "(on behalf of Anita Rao)" or "(escalated to Admin)" when the user is not the normal approver. */
    private String actingNote(ApprovalStep step, User user) {
        if (canActDirectly(step, user)) {
            return null;
        }
        if (isEscalatedTo(step, user)) {
            return "(escalated to " + user.getFullName() + ")";
        }
        return delegatorFor(step, user).map(from -> "(on behalf of " + from.getFullName() + ")").orElse(null);
    }

    private String withNote(String comments, String note) {
        if (note == null) {
            return comments;
        }
        return comments == null || comments.isBlank() ? note : comments.trim() + " " + note;
    }

    private boolean matchesScope(ApprovalRule rule, PurchaseRequisition requisition) {
        boolean departmentOk = rule.getDepartment() == null
                || rule.getDepartment().getId().equals(requisition.getDepartment().getId());
        boolean categoryOk = rule.getCategory() == null
                || rule.getCategory().getId().equals(requisition.getCategory().getId());
        return departmentOk && categoryOk;
    }

    private boolean amountInRange(ApprovalRule rule, BigDecimal total) {
        return total.compareTo(rule.getMinAmount()) >= 0
                && (rule.getMaxAmount() == null || total.compareTo(rule.getMaxAmount()) <= 0);
    }

    private int slaHoursFor(int level) {
        return ruleRepository.findByActiveTrueOrderByApprovalLevelAsc().stream()
                .filter(r -> r.getApprovalLevel() == level)
                .map(ApprovalRule::getSlaHours)
                .findFirst()
                .orElse(DEFAULT_SLA_HOURS);
    }

    private void notifyApprover(ApprovalStep step, PurchaseRequisition requisition) {
        String title = "Approval needed: " + requisition.getPrNumber();
        String message = requisition.getTitle() + " (Rs " + requisition.getTotalAmount() + ") from "
                + requisition.getRequester().getFullName() + " - level " + step.getApprovalLevel();
        if (step.getAssignedTo() != null) {
            notificationService.notifyUser(step.getAssignedTo().getId(), "APPROVAL_REQUIRED", title, message, requisition.getId());
        } else {
            notificationService.notifyRole(step.getApproverRole().getName(), "APPROVAL_REQUIRED", title, message, requisition.getId());
        }
    }

    private String describeLevels(Collection<ApprovalStep> steps) {
        StringJoiner joiner = new StringJoiner(", ");
        steps.forEach(s -> joiner.add("L" + s.getApprovalLevel() + " " + s.getStatus()));
        return joiner.toString();
    }

    private String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}