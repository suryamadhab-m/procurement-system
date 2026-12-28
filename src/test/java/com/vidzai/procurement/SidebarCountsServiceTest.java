package com.vidzai.procurement;

import com.vidzai.procurement.dto.AutoPoPlan;
import com.vidzai.procurement.dto.PurchaseOrderResponse;
import com.vidzai.procurement.dto.RequisitionItemRequest;
import com.vidzai.procurement.dto.RequisitionRequest;
import com.vidzai.procurement.dto.RequisitionResponse;
import com.vidzai.procurement.dto.SidebarCountsResponse;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.service.NotificationService;
import com.vidzai.procurement.service.PurchaseOrderLifecycleService;
import com.vidzai.procurement.service.PurchaseOrderService;
import com.vidzai.procurement.service.RequisitionService;
import com.vidzai.procurement.service.SidebarCountsService;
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

/** The numbers on the menu: pending approvals, page updates, new supplier orders. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SidebarCountsServiceTest {

    @Autowired SidebarCountsService countsService;
    @Autowired NotificationService notificationService;
    @Autowired RequisitionService requisitionService;
    @Autowired PurchaseOrderService purchaseOrderService;
    @Autowired PurchaseOrderLifecycleService lifecycleService;
    @Autowired PurchaseRequisitionRepository requisitionRepository;
    @Autowired SupplierRepository supplierRepository;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired EntityManager entityManager;

    @Test
    void managerSeesASubmittedRequestWaitingForApproval() {
        long before = countsService.counts(id("MGR-001")).pendingApprovals();

        RequisitionResponse created = requisitionService.create(laptopRequest(1), id("EMP-001"));
        requisitionService.submit(created.getId(), id("EMP-001"));
        entityManager.flush();

        assertThat(countsService.counts(id("MGR-001")).pendingApprovals()).isEqualTo(before + 1);
        assertThat(countsService.counts(id("EMP-001")).pendingApprovals()).isZero();
    }

    @Test
    void updatesAreCountedPerPageAndClearedWhenThePageIsOpened() {
        Long rahul = id("EMP-001");
        SidebarCountsResponse before = countsService.counts(rahul);

        notificationService.notifyUser(rahul, "REQUISITION_APPROVED", "Approved", "Your request was approved", null);
        notificationService.notifyUser(rahul, "PO_DISPATCHED", "Dispatched", "Your order is on the way", null);

        SidebarCountsResponse after = countsService.counts(rahul);
        assertThat(after.requisitionUpdates()).isEqualTo(before.requisitionUpdates() + 1);
        assertThat(after.purchaseOrderUpdates()).isEqualTo(before.purchaseOrderUpdates() + 1);

        SidebarCountsResponse seen = countsService.markSeen(rahul, SidebarCountsService.Group.REQUISITIONS);
        assertThat(seen.requisitionUpdates()).isZero();
        assertThat(seen.purchaseOrderUpdates()).isEqualTo(after.purchaseOrderUpdates());   // other page untouched

        seen = countsService.markSeen(rahul, SidebarCountsService.Group.PURCHASE_ORDERS);
        assertThat(seen.purchaseOrderUpdates()).isZero();
    }

    @Test
    void supplierSeesNewOrdersUntilTheyAccept() {
        Long apexLogin = id("SUPU-001");
        long before = countsService.counts(apexLogin).newSupplierOrders();

        PurchaseOrderResponse po = autoPoForApex();
        entityManager.flush();
        assertThat(countsService.counts(apexLogin).newSupplierOrders()).isEqualTo(before + 1);

        lifecycleService.acceptBySupplier(po.getId(), apexLogin);
        entityManager.flush();
        assertThat(countsService.counts(apexLogin).newSupplierOrders()).isEqualTo(before);
    }

    // ---------- helpers ----------

    private PurchaseOrderResponse autoPoForApex() {
        RequisitionResponse created = requisitionService.create(laptopRequest(1), id("EMP-001"));
        PurchaseRequisition requisition = requisitionRepository.findById(created.getId()).orElseThrow();
        requisition.setStatus(RequisitionStatus.APPROVED);
        requisition = requisitionRepository.saveAndFlush(requisition);

        Supplier apex = supplierRepository.findAll().stream()
                .filter(s -> s.getSupplierCode().equals("SUP-0001"))
                .findFirst().orElseThrow();
        Long itemId = requisition.getItems().get(0).getId();
        AutoPoPlan plan = new AutoPoPlan(apex, Map.of(itemId, new BigDecimal("52000")), 5,
                new BigDecimal("86.31"), "Test plan");
        return purchaseOrderService.createAutomatic(requisition, plan, id("FIN-001"));
    }

    private RequisitionRequest laptopRequest(int quantity) {
        RequisitionItemRequest item = new RequisitionItemRequest();
        item.setItemName("Laptop");
        item.setQuantity(BigDecimal.valueOf(quantity));
        item.setEstimatedUnitPrice(new BigDecimal("50000"));

        RequisitionRequest request = new RequisitionRequest();
        request.setTitle("Laptop for a new hire");
        request.setJustification("Required for a new developer");
        request.setCategoryId(categoryRepository.findAll().stream()
                .filter(category -> category.getCode().equals("IT_HW"))
                .findFirst().orElseThrow().getId());
        request.setItems(List.of(item));
        return request;
    }

    private Long id(String employeeCode) {
        return userRepository.findByEmployeeCode(employeeCode).orElseThrow().getId();
    }
}
