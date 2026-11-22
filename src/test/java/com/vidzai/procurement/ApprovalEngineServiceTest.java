package com.vidzai.procurement;

import com.vidzai.procurement.entity.*;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.repository.*;
import com.vidzai.procurement.service.ApprovalEngineService;
import com.vidzai.procurement.service.BudgetService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Proves the approval rules: routing by amount and budget, permissions, approve / reject / return. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ApprovalEngineServiceTest {

    @Autowired ApprovalEngineService engine;
    @Autowired BudgetService budgetService;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired BudgetRepository budgetRepository;
    @Autowired PurchaseRequisitionRepository requisitionRepository;
    @Autowired ApprovalStepRepository stepRepository;

    // ---------------------------------------------------------------- routing

    @Test
    void smallRequisitionNeedsManagerAndProcurementOnly() {
        PurchaseRequisition pr = submitted("EMP-001", "40000");          // Rahul, Rs 40,000

        List<ApprovalStep> steps = steps(pr);
        assertThat(steps).extracting(ApprovalStep::getStatus)
                .containsExactly(StepStatus.PENDING, StepStatus.WAITING, StepStatus.SKIPPED);
        assertThat(steps.get(0).getAssignedTo().getEmployeeCode()).isEqualTo("MGR-001");   // Anita
        assertThat(steps.get(0).getDueAt()).isNotNull();
        assertThat(pr.getStatus()).isEqualTo(RequisitionStatus.PENDING_MANAGER);
        assertThat(pr.getCurrentApprovalLevel()).isEqualTo(1);
    }

    @Test
    void bigRequisitionGoesThroughAllThreeLevelsAndCommitsBudget() {
        PurchaseRequisition pr = submitted("EMP-001", "250000");         // Rahul, Rs 2,50,000
        BigDecimal budgetBefore = budgetService.available(pr.getDepartment().getId());

        engine.approve(pendingStep(pr).getId(), id("MGR-001"), "OK from manager");
        assertThat(pr.getStatus()).isEqualTo(RequisitionStatus.PENDING_PROCUREMENT);

        engine.approve(pendingStep(pr).getId(), id("PRO-001"), "Supplier checked");
        assertThat(pr.getStatus()).isEqualTo(RequisitionStatus.PENDING_FINANCE);

        engine.approve(pendingStep(pr).getId(), id("FIN-001"), null);
        assertThat(pr.getStatus()).isEqualTo(RequisitionStatus.APPROVED);
        assertThat(pr.getClosedAt()).isNotNull();
        assertThat(steps(pr)).extracting(ApprovalStep::getStatus)
                .containsOnly(StepStatus.APPROVED);
        assertThat(budgetService.available(pr.getDepartment().getId()))
                .isEqualByComparingTo(budgetBefore.subtract(new BigDecimal("250000")));
    }

    @Test
    void financeIsRequiredWhenBudgetIsShortEvenBelowOneLakh() {
        User admin = userRepository.findByEmployeeCode("ADM-001").orElseThrow();
        Budget admBudget = budgetRepository
                .findByDepartment_IdAndFiscalYear(admin.getDepartment().getId(), budgetService.currentFiscalYear())
                .orElseThrow();
        admBudget.setCommittedAmount(new BigDecimal("750000"));           // only Rs 50,000 left of 8,00,000

        PurchaseRequisition pr = submitted("ADM-001", "60000");          // under 1 lakh, but over budget

        assertThat(steps(pr).get(2).getStatus()).isEqualTo(StepStatus.WAITING);   // L3 Finance needed
    }

    // ---------------------------------------------------------------- permissions

    @Test
    void requesterCannotApproveOwnRequisition() {
        PurchaseRequisition pr = submitted("EMP-001", "40000");
        assertThrows(ForbiddenActionException.class,
                () -> engine.approve(pendingStep(pr).getId(), id("EMP-001"), null));
    }

    @Test
    void onlyTheAssignedManagerCanApproveLevelOne() {
        PurchaseRequisition pr = submitted("EMP-001", "40000");          // assigned to Anita
        assertThrows(ForbiddenActionException.class,
                () -> engine.approve(pendingStep(pr).getId(), id("MGR-002"), null));    // Karan
    }

    @Test
    void wrongRoleCannotApprove() {
        PurchaseRequisition pr = submitted("EMP-001", "40000");
        engine.approve(pendingStep(pr).getId(), id("MGR-001"), null);    // now at L2 Procurement
        assertThrows(ForbiddenActionException.class,
                () -> engine.approve(pendingStep(pr).getId(), id("FIN-001"), null));    // Finance at L2
    }

    // ---------------------------------------------------------------- reject and return

    @Test
    void rejectNeedsCommentsAndClosesTheRequisition() {
        PurchaseRequisition pr = submitted("EMP-001", "120000");
        Long stepId = pendingStep(pr).getId();

        assertThrows(BadRequestException.class, () -> engine.reject(stepId, id("MGR-001"), "  "));

        engine.reject(stepId, id("MGR-001"), "Not in this quarter's plan");
        assertThat(pr.getStatus()).isEqualTo(RequisitionStatus.REJECTED);
        assertThat(steps(pr)).extracting(ApprovalStep::getStatus)
                .containsExactly(StepStatus.REJECTED, StepStatus.SKIPPED, StepStatus.SKIPPED);

        assertThrows(InvalidRequestStateException.class,
                () -> engine.approve(stepId, id("MGR-001"), null));       // already decided
    }

    @Test
    void returnedRequisitionCanBeSubmittedAgainWithFreshSteps() {
        PurchaseRequisition pr = submitted("EMP-001", "40000");
        engine.returnForChanges(pendingStep(pr).getId(), id("MGR-001"), "Please add the laptop model");
        assertThat(pr.getStatus()).isEqualTo(RequisitionStatus.RETURNED);

        engine.startApproval(pr);                                         // requester resubmits

        assertThat(pr.getStatus()).isEqualTo(RequisitionStatus.PENDING_MANAGER);
        assertThat(steps(pr)).hasSize(3);
        assertThat(steps(pr)).extracting(ApprovalStep::getStatus)
                .containsExactly(StepStatus.PENDING, StepStatus.WAITING, StepStatus.SKIPPED);
    }

    // ---------------------------------------------------------------- helpers

    /** Saves a one-item requisition for the given employee and starts approval. */
    private PurchaseRequisition submitted(String employeeCode, String amount) {
        User requester = userRepository.findByEmployeeCode(employeeCode).orElseThrow();
        Category itHardware = categoryRepository.findAll().stream()
                .filter(c -> c.getCode().equals("IT_HW")).findFirst().orElseThrow();

        PurchaseRequisition pr = new PurchaseRequisition();
        pr.setPrNumber("PR-T-" + System.nanoTime());
        pr.setTitle("Test purchase");
        pr.setRequester(requester);
        pr.setDepartment(requester.getDepartment());
        pr.setCategory(itHardware);

        RequisitionItem item = new RequisitionItem();
        item.setItemName("Test item");
        item.setQuantity(BigDecimal.ONE);
        item.setEstimatedUnitPrice(new BigDecimal(amount));
        item.calculateLineTotal();
        pr.addItem(item);
        pr.recalculateTotal();
        requisitionRepository.saveAndFlush(pr);

        engine.startApproval(pr);
        return pr;
    }

    private List<ApprovalStep> steps(PurchaseRequisition pr) {
        return stepRepository.findByRequisition_IdOrderByApprovalLevelAsc(pr.getId());
    }

    private ApprovalStep pendingStep(PurchaseRequisition pr) {
        return steps(pr).stream().filter(s -> s.getStatus() == StepStatus.PENDING).findFirst().orElseThrow();
    }

    private Long id(String employeeCode) {
        return userRepository.findByEmployeeCode(employeeCode).orElseThrow().getId();
    }
}