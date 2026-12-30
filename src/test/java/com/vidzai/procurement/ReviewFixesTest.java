package com.vidzai.procurement;

import com.vidzai.procurement.dto.AutoPoPlan;
import com.vidzai.procurement.dto.GoodsReturnResponse;
import com.vidzai.procurement.dto.PurchaseOrderResponse;
import com.vidzai.procurement.dto.ReceiptLine;
import com.vidzai.procurement.dto.RequisitionItemRequest;
import com.vidzai.procurement.dto.RequisitionRequest;
import com.vidzai.procurement.dto.RequisitionResponse;
import com.vidzai.procurement.dto.ReturnCreate;
import com.vidzai.procurement.dto.ReturnDecision;
import com.vidzai.procurement.entity.ApprovalStep;
import com.vidzai.procurement.entity.Budget;
import com.vidzai.procurement.entity.StepStatus;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.repository.ApprovalStepRepository;
import com.vidzai.procurement.service.ApprovalEngineService;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.repository.BudgetRepository;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.service.BudgetService;
import com.vidzai.procurement.service.GoodsReturnService;
import com.vidzai.procurement.service.PurchaseOrderLifecycleService;
import com.vidzai.procurement.service.PurchaseOrderService;
import com.vidzai.procurement.service.RequisitionService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Fixes from the code review:
 * closing a PO spends only the goods kept (a laptop sent back for a credit note is not spent), and
 * level 1 without a reporting manager is approved only by a Manager of the requester's department.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ReviewFixesTest {

    @Autowired RequisitionService requisitionService;
    @Autowired PurchaseOrderService purchaseOrderService;
    @Autowired PurchaseOrderLifecycleService lifecycleService;
    @Autowired GoodsReturnService goodsReturnService;
    @Autowired BudgetService budgetService;
    @Autowired BudgetRepository budgetRepository;
    @Autowired PurchaseRequisitionRepository requisitionRepository;
    @Autowired SupplierRepository supplierRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired UserRepository userRepository;
    @Autowired EntityManager entityManager;
    @Autowired ApprovalEngineService approvalEngineService;
    @Autowired ApprovalStepRepository approvalStepRepository;

    @Test
    void aCreditNoteIsNotCountedAsSpent() {
        PurchaseOrderResponse po = autoPoForApex(2);                       // 2 laptops at 52,000 + 18% GST
        Long vikram = id("PRO-001");
        Long apex = id("SUPU-001");
        lifecycleService.acceptBySupplier(po.getId(), apex);
        lifecycleService.receiveGoods(po.getId(), vikram, List.of(line(po, "2")));
        entityManager.flush();

        GoodsReturnResponse goodsReturn = goodsReturnService.raise(vikram, po.getId(),
                new ReturnCreate(po.getItems().get(0).getId(), BigDecimal.ONE, "DAMAGED", "Screen cracked"));
        goodsReturnService.respond(apex, goodsReturn.id(), new ReturnDecision("ACCEPT", "CREDIT_NOTE", null));
        goodsReturnService.close(vikram, goodsReturn.id(), "Credit note received");
        entityManager.flush();

        Long department = userRepository.findByEmployeeCode("EMP-001").orElseThrow().getDepartment().getId();
        BigDecimal spentBefore = budget(department).getConsumedAmount();

        lifecycleService.closePo(po.getId(), vikram);
        entityManager.flush();

        // Only 1 laptop was kept: 52,000 + 18% GST = 61,360 (not the PO's 1,22,720)
        assertThat(budget(department).getConsumedAmount().subtract(spentBefore)).isEqualByComparingTo("61360");
    }

    @Test
    void levelOneWithoutAReportingManagerStaysInTheDepartment() {
        User rahul = userRepository.findByEmployeeCode("EMP-001").orElseThrow();
        rahul.setManager(null);                                            // e.g. a new user added without a manager
        userRepository.saveAndFlush(rahul);

        RequisitionResponse created = requisitionService.create(laptopRequest(1), rahul.getId());
        requisitionService.submit(created.getId(), rahul.getId());
        ApprovalStep levelOne = approvalStepRepository.findByRequisition_IdOrderByApprovalLevelAsc(created.getId()).get(0);
        assertThat(levelOne.getAssignedTo()).isNull();

        assertThatThrownBy(() -> approvalEngineService.approve(levelOne.getId(), id("MGR-002"), null))   // Karan, HR
                .isInstanceOf(ForbiddenActionException.class)
                .hasMessageContaining("own department");
        assertThat(approvalEngineService.approve(levelOne.getId(), id("MGR-001"), null).getStatus())  // Anita, IT
                .isEqualTo(StepStatus.APPROVED);
    }

    private Budget budget(Long departmentId) {
        return budgetRepository.findByDepartment_IdAndFiscalYear(departmentId, budgetService.currentFiscalYear())
                .orElseThrow();
    }

    private ReceiptLine line(PurchaseOrderResponse po, String quantity) {
        ReceiptLine line = new ReceiptLine();
        line.setPoItemId(po.getItems().get(0).getId());
        line.setQuantityReceived(new BigDecimal(quantity));
        return line;
    }

    private RequisitionRequest laptopRequest(int quantity) {
        RequisitionItemRequest item = new RequisitionItemRequest();
        item.setItemName("Laptop");
        item.setQuantity(BigDecimal.valueOf(quantity));
        item.setEstimatedUnitPrice(new BigDecimal("50000"));

        RequisitionRequest request = new RequisitionRequest();
        request.setTitle("Laptops for the team");
        request.setJustification("Needed for new developers");
        request.setCategoryId(categoryRepository.findAll().stream()
                .filter(category -> category.getCode().equals("IT_HW"))
                .findFirst().orElseThrow().getId());
        request.setItems(List.of(item));
        return request;
    }

    private PurchaseOrderResponse autoPoForApex(int quantity) {
        RequisitionResponse created = requisitionService.create(laptopRequest(quantity), id("EMP-001"));
        PurchaseRequisition requisition = requisitionRepository.findById(created.getId()).orElseThrow();
        requisition.setStatus(RequisitionStatus.APPROVED);
        requisition = requisitionRepository.saveAndFlush(requisition);

        Long itemId = requisition.getItems().get(0).getId();
        AutoPoPlan plan = new AutoPoPlan(apex(), Map.of(itemId, new BigDecimal("52000")), 5,
                new BigDecimal("86.31"), "Test plan");
        PurchaseOrderResponse po = purchaseOrderService.createAutomatic(requisition, plan, id("FIN-001"));
        entityManager.flush();
        return po;
    }

    private Supplier apex() {
        return supplierRepository.findAll().stream()
                .filter(s -> s.getSupplierCode().equals("SUP-0001"))
                .findFirst().orElseThrow();
    }

    private Long id(String employeeCode) {
        return userRepository.findByEmployeeCode(employeeCode).orElseThrow().getId();
    }
}
