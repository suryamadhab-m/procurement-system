package com.vidzai.procurement;

import com.vidzai.procurement.entity.*;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.repository.*;
import com.vidzai.procurement.service.BudgetService;
import com.vidzai.procurement.service.UserAccessService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Checks the Milestone 2 foundation: sample data, entity mappings and shared services. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FoundationEntitiesTest {

    @Autowired UserRepository userRepository;
    @Autowired RoleRepository roleRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired ApprovalRuleRepository approvalRuleRepository;
    @Autowired PurchaseRequisitionRepository requisitionRepository;
    @Autowired ApprovalStepRepository stepRepository;
    @Autowired UserAccessService userAccessService;
    @Autowired BudgetService budgetService;

    @Test
    void sampleUsersRolesAndManagersAreLoaded() {
        User rahul = userRepository.findByEmployeeCode("EMP-001").orElseThrow();
        assertThat(rahul.hasRole("EMPLOYEE")).isTrue();
        assertThat(rahul.getManager().getEmployeeCode()).isEqualTo("MGR-001");
        assertThat(userRepository.findByRoles_NameAndActiveTrue("MANAGER")).hasSize(2);
    }

    @Test
    void approvalRulesAndBudgetsAreLoaded() {
        assertThat(approvalRuleRepository.findByActiveTrueOrderByApprovalLevelAsc())
                .extracting(ApprovalRule::getApprovalLevel).containsExactly(1, 2, 3);
        User rahul = userRepository.findByEmployeeCode("EMP-001").orElseThrow();
        assertThat(budgetService.available(rahul.getDepartment().getId())).isEqualByComparingTo("5000000");
    }

    @Test
    void requisitionWithItemsAndApprovalStepCanBeSaved() {
        User rahul = userRepository.findByEmployeeCode("EMP-001").orElseThrow();
        Category itHardware = categoryRepository.findAll().stream()
                .filter(c -> c.getCode().equals("IT_HW")).findFirst().orElseThrow();

        PurchaseRequisition pr = new PurchaseRequisition();
        pr.setPrNumber("PR-TEST-00001");
        pr.setTitle("Laptops for new joiners");
        pr.setRequester(rahul);
        pr.setDepartment(rahul.getDepartment());
        pr.setCategory(itHardware);

        RequisitionItem item = new RequisitionItem();
        item.setItemName("Laptop");
        item.setQuantity(new BigDecimal("5"));
        item.setEstimatedUnitPrice(new BigDecimal("50000"));
        item.calculateLineTotal();
        pr.addItem(item);
        pr.recalculateTotal();
        requisitionRepository.saveAndFlush(pr);

        ApprovalStep step = new ApprovalStep();
        step.setRequisition(pr);
        step.setApprovalLevel(1);
        step.setApproverRole(roleRepository.findByName("MANAGER").orElseThrow());
        step.setAssignedTo(rahul.getManager());
        step.setStatus(StepStatus.PENDING);
        step.setDueAt(LocalDateTime.now().plusHours(48));
        stepRepository.saveAndFlush(step);

        PurchaseRequisition saved = requisitionRepository.findByPrNumber("PR-TEST-00001").orElseThrow();
        assertThat(saved.getTotalAmount()).isEqualByComparingTo("250000");
        assertThat(saved.getItems()).hasSize(1);
        assertThat(saved.getStatus()).isEqualTo(RequisitionStatus.DRAFT);
        assertThat(stepRepository.findByRequisition_IdOrderByApprovalLevelAsc(saved.getId())).hasSize(1);
    }

    @Test
    void employeeCannotDoAdminActions() {
        User rahul = userRepository.findByEmployeeCode("EMP-001").orElseThrow();
        assertThrows(ForbiddenActionException.class,
                () -> userAccessService.requireAnyRole(rahul.getId(), "ADMIN"));
    }
}