package com.vidzai.procurement;

import com.vidzai.procurement.dto.RequisitionItemRequest;
import com.vidzai.procurement.dto.RequisitionRequest;
import com.vidzai.procurement.dto.RequisitionResponse;
import com.vidzai.procurement.entity.ApprovalStep;
import com.vidzai.procurement.entity.StepStatus;
import com.vidzai.procurement.repository.ApprovalStepRepository;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.NotificationRepository;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.service.DueSoonReminderService;
import com.vidzai.procurement.service.RequisitionService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The approver is reminded once when 75% of the deadline is used, before escalation. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class DueSoonReminderTest {

    @Autowired DueSoonReminderService reminderService;
    @Autowired RequisitionService requisitionService;
    @Autowired ApprovalStepRepository stepRepository;
    @Autowired NotificationRepository notificationRepository;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired EntityManager entityManager;

    @Test
    void approverIsRemindedOnceWhenTheDeadlineIsNear() {
        ApprovalStep step = submittedLevelOneStep();
        step.setDueAt(LocalDateTime.now().plusHours(2));          // 2 h left of 48 h: past 75%
        stepRepository.saveAndFlush(step);

        assertThat(reminderService.remindDueSoon()).isEqualTo(1);
        entityManager.flush();
        String title = "Due soon: " + step.getRequisition().getPrNumber() + " (level 1)";
        assertThat(notificationRepository.existsByTypeAndReferenceIdAndTitle(
                "APPROVAL_DUE_SOON", step.getRequisition().getId(), title)).isTrue();

        assertThat(reminderService.remindDueSoon()).isZero();      // not sent twice
    }

    @Test
    void noReminderWhileThereIsPlentyOfTime() {
        ApprovalStep step = submittedLevelOneStep();
        step.setDueAt(LocalDateTime.now().plusHours(30));         // 30 h left of 48 h
        stepRepository.saveAndFlush(step);

        assertThat(reminderService.remindDueSoon()).isZero();
    }

    @Test
    void overdueStepsAreLeftToEscalation() {
        ApprovalStep step = submittedLevelOneStep();
        step.setDueAt(LocalDateTime.now().minusHours(1));
        stepRepository.saveAndFlush(step);

        assertThat(reminderService.remindDueSoon()).isZero();
    }

    private ApprovalStep submittedLevelOneStep() {
        RequisitionItemRequest item = new RequisitionItemRequest();
        item.setItemName("Laptop");
        item.setQuantity(BigDecimal.ONE);
        item.setEstimatedUnitPrice(new BigDecimal("50000"));

        RequisitionRequest request = new RequisitionRequest();
        request.setTitle("Laptop for a new developer");
        request.setJustification("New joiner");
        request.setCategoryId(categoryRepository.findAll().stream()
                .filter(category -> category.getCode().equals("IT_HW"))
                .findFirst().orElseThrow().getId());
        request.setItems(List.of(item));

        Long rahul = userRepository.findByEmployeeCode("EMP-001").orElseThrow().getId();
        RequisitionResponse created = requisitionService.create(request, rahul);
        requisitionService.submit(created.getId(), rahul);
        entityManager.flush();

        // Other tests' pending steps must not count here
        stepRepository.findByStatusOrderByDueAtAsc(StepStatus.PENDING).stream()
                .filter(s -> !s.getRequisition().getId().equals(created.getId()))
                .forEach(s -> {
                    s.setDueAt(LocalDateTime.now().plusDays(30));
                    stepRepository.save(s);
                });

        return stepRepository.findByRequisition_IdOrderByApprovalLevelAsc(created.getId()).stream()
                .filter(s -> s.getStatus() == StepStatus.PENDING)
                .findFirst().orElseThrow();
    }
}
