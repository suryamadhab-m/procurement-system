package com.vidzai.procurement.service;

import com.vidzai.procurement.entity.ApprovalStep;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.StepStatus;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.repository.ApprovalStepRepository;
import com.vidzai.procurement.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Approval escalation. Every approval level has a deadline (its SLA hours, set on the Admin settings page).
 * When a PENDING step passes its deadline, the approver gets a reminder and the step is escalated to an Admin,
 * who can then approve, reject or return it. The original approver can still act too.
 * Runs every 15 minutes (app.escalation.check-ms) and on demand from the Admin settings page.
 */
@Service
public class EscalationService {

    private static final Logger log = LoggerFactory.getLogger(EscalationService.class);

    private final ApprovalStepRepository stepRepository;
    private final UserRepository userRepository;
    private final SettingsService settingsService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;
    private final UserAccessService userAccessService;

    public EscalationService(ApprovalStepRepository stepRepository,
                             UserRepository userRepository,
                             SettingsService settingsService,
                             NotificationService notificationService,
                             AuditLogService auditLogService,
                             UserAccessService userAccessService) {
        this.stepRepository = stepRepository;
        this.userRepository = userRepository;
        this.settingsService = settingsService;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
        this.userAccessService = userAccessService;
    }

    /** Timer: skipped when escalation is switched off in Admin settings. */
    @Scheduled(fixedDelayString = "${app.escalation.check-ms:900000}", initialDelayString = "${app.escalation.initial-delay-ms:60000}")
    @Transactional
    public void scheduledCheck() {
        if (!settingsService.escalationEnabled()) {
            return;
        }
        int escalated = escalateOverdue(null);
        if (escalated > 0) {
            log.info("Escalated {} overdue approval step(s)", escalated);
        }
    }

    /** "Check overdue approvals now" on the Admin settings page. */
    @Transactional
    public int runNow(Long adminUserId) {
        userAccessService.requireAnyRole(adminUserId, "ADMIN");
        return escalateOverdue(adminUserId);
    }

    /** Escalates every PENDING step past its deadline that was not escalated yet. Returns how many. */
    @Transactional
    public int escalateOverdue(Long actingUserId) {
        Optional<User> admin = userRepository.findByRoles_NameAndActiveTrue("ADMIN").stream()
                .min(Comparator.comparing(User::getId));
        if (admin.isEmpty()) {
            return 0;
        }
        LocalDateTime now = LocalDateTime.now();
        List<ApprovalStep> overdue = stepRepository.findByStatusOrderByDueAtAsc(StepStatus.PENDING).stream()
                .filter(step -> step.getDueAt() != null && step.getDueAt().isBefore(now))
                .filter(step -> step.getEscalatedTo() == null)
                .toList();

        for (ApprovalStep step : overdue) {
            PurchaseRequisition requisition = step.getRequisition();
            step.setEscalatedTo(admin.get());
            stepRepository.save(step);

            String what = requisition.getPrNumber() + " (level " + step.getApprovalLevel() + ")";
            auditLogService.log("REQUISITION", requisition.getId(), "ESCALATED_L" + step.getApprovalLevel(),
                    actingUserId != null ? actingUserId : admin.get().getId(),
                    "Deadline passed; escalated to " + admin.get().getFullName());
            notificationService.notifyUser(admin.get().getId(), "APPROVAL_ESCALATED", "Escalated to you: " + what,
                    "Nobody acted on " + what + " before its deadline. You can approve, reject or return it.",
                    requisition.getId());
            String reminder = what + " is past its deadline and was escalated to Admin. Please act on it.";
            if (step.getAssignedTo() != null) {
                notificationService.notifyUser(step.getAssignedTo().getId(), "APPROVAL_OVERDUE",
                        "Overdue: " + requisition.getPrNumber(), reminder, requisition.getId());
            } else {
                notificationService.notifyRole(step.getApproverRole().getName(), "APPROVAL_OVERDUE",
                        "Overdue: " + requisition.getPrNumber(), reminder, requisition.getId());
            }
        }
        return overdue.size();
    }
}
