package com.vidzai.procurement.service;

import com.vidzai.procurement.entity.ApprovalRule;
import com.vidzai.procurement.entity.ApprovalStep;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.StepStatus;
import com.vidzai.procurement.repository.ApprovalRuleRepository;
import com.vidzai.procurement.repository.ApprovalStepRepository;
import com.vidzai.procurement.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * "Due soon" reminder: when 75% of an approval step's time is used up (e.g. 36 h of a 48 h deadline),
 * the approver gets one reminder, before the step is escalated to Admin at the deadline.
 * Sent only once per step. Runs every 15 minutes, together with the escalation check.
 */
@Service
public class DueSoonReminderService {

    static final String TYPE = "APPROVAL_DUE_SOON";
    private static final double REMIND_AT = 0.75;                 // share of the deadline used up
    private static final int DEFAULT_SLA_HOURS = 48;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd MMM, HH:mm");
    private static final Logger log = LoggerFactory.getLogger(DueSoonReminderService.class);

    private final ApprovalStepRepository stepRepository;
    private final ApprovalRuleRepository ruleRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationService notificationService;

    public DueSoonReminderService(ApprovalStepRepository stepRepository,
                                  ApprovalRuleRepository ruleRepository,
                                  NotificationRepository notificationRepository,
                                  NotificationService notificationService) {
        this.stepRepository = stepRepository;
        this.ruleRepository = ruleRepository;
        this.notificationRepository = notificationRepository;
        this.notificationService = notificationService;
    }

    @Scheduled(fixedDelayString = "${app.escalation.check-ms:900000}", initialDelayString = "${app.escalation.initial-delay-ms:60000}")
    @Transactional
    public void scheduledCheck() {
        int sent = remindDueSoon();
        if (sent > 0) {
            log.info("Sent {} due-soon approval reminder(s)", sent);
        }
    }

    /** Sends the reminder for every PENDING step that has used 75% of its time. Returns how many steps. */
    @Transactional
    public int remindDueSoon() {
        Map<Integer, Integer> slaByLevel = ruleRepository.findAllByOrderByApprovalLevelAsc().stream()
                .collect(Collectors.toMap(ApprovalRule::getApprovalLevel, ApprovalRule::getSlaHours, (a, b) -> a));
        LocalDateTime now = LocalDateTime.now();
        int sent = 0;

        List<ApprovalStep> pending = stepRepository.findByStatusOrderByDueAtAsc(StepStatus.PENDING);
        for (ApprovalStep step : pending) {
            if (step.getDueAt() == null || !step.getDueAt().isAfter(now) || step.getEscalatedTo() != null) {
                continue;                                        // already overdue: escalation handles it
            }
            long slaMinutes = slaByLevel.getOrDefault(step.getApprovalLevel(), DEFAULT_SLA_HOURS) * 60L;
            long minutesLeft = Duration.between(now, step.getDueAt()).toMinutes();
            if (minutesLeft > slaMinutes * (1 - REMIND_AT)) {
                continue;                                        // still plenty of time
            }

            PurchaseRequisition pr = step.getRequisition();
            String title = "Due soon: " + pr.getPrNumber() + " (level " + step.getApprovalLevel() + ")";
            if (notificationRepository.existsByTypeAndReferenceIdAndTitle(TYPE, pr.getId(), title)) {
                continue;                                        // reminded already
            }
            String message = pr.getPrNumber() + " \"" + pr.getTitle() + "\" needs your decision by "
                    + step.getDueAt().format(TIME) + ". After that it is escalated to Admin.";
            if (step.getAssignedTo() != null) {
                notificationService.notifyUser(step.getAssignedTo().getId(), TYPE, title, message, pr.getId());
            } else {
                notificationService.notifyRole(step.getApproverRole().getName(), TYPE, title, message, pr.getId());
            }
            sent++;
        }
        return sent;
    }
}
