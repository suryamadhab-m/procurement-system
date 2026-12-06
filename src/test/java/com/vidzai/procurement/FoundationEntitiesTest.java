package com.vidzai.procurement;

import com.vidzai.procurement.entity.*;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.repository.*;
import com.vidzai.procurement.service.BudgetService;
import com.vidzai.procurement.service.PoHistoryService;
import com.vidzai.procurement.service.UserAccessService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Checks the Milestone 2 and 3 foundation: sample data, entity mappings and shared services. */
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
    @Autowired SupplierRepository supplierRepository;
    @Autowired PurchaseOrderRepository purchaseOrderRepository;
    @Autowired PoStatusHistoryRepository poStatusHistoryRepository;
    @Autowired SupplierPerformanceRepository supplierPerformanceRepository;
    @Autowired PoHistoryService poHistoryService;
    @Autowired BudgetRepository budgetRepository;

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
        PurchaseRequisition pr = newRequisition("PR-TEST-00001");
        requisitionRepository.saveAndFlush(pr);

        User rahul = pr.getRequester();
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

    @Test
    void purchaseOrderWithItemHistoryAndRatingCanBeSaved() {
        PurchaseRequisition pr = newRequisition("PR-TEST-00002");
        requisitionRepository.saveAndFlush(pr);

        User vikram = userRepository.findByEmployeeCode("PRO-001").orElseThrow();
        Supplier apex = supplierRepository.findAll().stream()
                .filter(s -> s.getSupplierCode().equals("SUP-0001")).findFirst().orElseThrow();

        PurchaseOrder po = new PurchaseOrder();
        po.setPoNumber("PO-TEST-00001");
        po.setRequisition(pr);
        po.setSupplier(apex);
        po.setCreatedBy(vikram);
        po.setOrderDate(LocalDate.now());

        // 5 x 48,500 = 2,42,500 before GST; 18% GST = 43,650; grand total 2,86,150
        PoItem item = new PoItem();
        item.setRequisitionItem(pr.getItems().get(0));
        item.setItemName("Laptop");
        item.setQuantity(new BigDecimal("5"));
        item.setUnitPrice(new BigDecimal("48500"));
        item.calculateLineTotal();
        po.addItem(item);
        po.recalculateTotals();
        purchaseOrderRepository.saveAndFlush(po);

        poHistoryService.record(po, null, PoStatus.CREATED, vikram.getId(), "Created from PR-TEST-00002");

        SupplierPerformance rating = new SupplierPerformance();
        rating.setSupplier(apex);
        rating.setPurchaseOrder(po);
        rating.setOnTimeScore(5);
        rating.setQualityScore(4);
        rating.setPriceScore(4);
        rating.setOverallScore(new BigDecimal("4.33"));
        rating.setEvaluatedBy(vikram);
        supplierPerformanceRepository.saveAndFlush(rating);

        PurchaseOrder saved = purchaseOrderRepository.findByPoNumber("PO-TEST-00001").orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(PoStatus.CREATED);
        assertThat(saved.getSubTotal()).isEqualByComparingTo("242500");
        assertThat(saved.getTaxAmount()).isEqualByComparingTo("43650");
        assertThat(saved.getGrandTotal()).isEqualByComparingTo("286150");
        assertThat(saved.getItems()).hasSize(1);
        assertThat(purchaseOrderRepository.existsByRequisition_IdAndStatusNot(pr.getId(), PoStatus.CANCELLED)).isTrue();
        assertThat(poStatusHistoryRepository.findByPurchaseOrder_IdOrderByIdAsc(saved.getId()))
                .extracting(PoStatusHistory::getToStatus).containsExactly("CREATED");
        assertThat(supplierPerformanceRepository.existsByPurchaseOrder_Id(saved.getId())).isTrue();
    }

    @Test
    void consumeMovesMoneyFromCommittedToConsumed() {
        User rahul = userRepository.findByEmployeeCode("EMP-001").orElseThrow();
        Long deptId = rahul.getDepartment().getId();

        budgetService.commit(deptId, new BigDecimal("250000"));
        budgetService.consume(deptId, new BigDecimal("250000"), new BigDecimal("286150"));

        Budget budget = budgetRepository
                .findByDepartment_IdAndFiscalYear(deptId, budgetService.currentFiscalYear()).orElseThrow();
        assertThat(budget.getCommittedAmount()).isEqualByComparingTo("0");
        assertThat(budget.getConsumedAmount()).isEqualByComparingTo("286150");
    }

    /** A DRAFT requisition by Rahul with one item: 5 laptops x 50,000. */
    private PurchaseRequisition newRequisition(String prNumber) {
        User rahul = userRepository.findByEmployeeCode("EMP-001").orElseThrow();
        Category itHardware = categoryRepository.findAll().stream()
                .filter(c -> c.getCode().equals("IT_HW")).findFirst().orElseThrow();

        PurchaseRequisition pr = new PurchaseRequisition();
        pr.setPrNumber(prNumber);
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
        return pr;
    }
}