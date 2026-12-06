package com.vidzai.procurement;

import com.vidzai.procurement.dto.CreatePurchaseOrderRequest;
import com.vidzai.procurement.dto.PoItemRequest;
import com.vidzai.procurement.dto.PurchaseOrderResponse;
import com.vidzai.procurement.dto.RequisitionItemRequest;
import com.vidzai.procurement.dto.RequisitionRequest;
import com.vidzai.procurement.dto.RequisitionResponse;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.PoStatusHistoryRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.service.PurchaseOrderService;
import com.vidzai.procurement.service.RequisitionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PurchaseOrderServiceTest {

    @Autowired PurchaseOrderService purchaseOrderService;
    @Autowired RequisitionService requisitionService;
    @Autowired PurchaseRequisitionRepository requisitionRepository;
    @Autowired PoStatusHistoryRepository historyRepository;
    @Autowired SupplierRepository supplierRepository;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;

    @Test
    void createsPoWithCorrectTotalsAndConvertsTheRequisition() {
        PurchaseRequisition requisition = approvedRequisition(5, "50000");

        PurchaseOrderResponse po = purchaseOrderService.create(
                poRequest(requisition, activeSupplierId(), 5, "48500"), id("PRO-001"));

        assertThat(po.getPoNumber()).startsWith("PO-" + LocalDate.now().getYear() + "-");
        assertThat(po.getStatus()).isEqualTo("CREATED");
        assertThat(po.getSubTotal()).isEqualByComparingTo("242500");
        assertThat(po.getTaxAmount()).isEqualByComparingTo("43650");
        assertThat(po.getGrandTotal()).isEqualByComparingTo("286150");
        assertThat(po.getItems()).hasSize(1);
        assertThat(po.getItems().get(0).getItemName()).isEqualTo("Laptop");
        assertThat(requisitionRepository.findById(requisition.getId()).orElseThrow().getStatus())
                .isEqualTo(RequisitionStatus.CONVERTED_TO_PO);
        assertThat(historyRepository.findByPurchaseOrder_IdOrderByIdAsc(po.getId()))
                .extracting(h -> h.getToStatus())
                .containsExactly("CREATED");
    }

    @Test
    void rejectsRequisitionThatIsNotApproved() {
        RequisitionResponse draft = requisitionService.create(requisitionRequest(1, "40000"), id("EMP-001"));
        PurchaseRequisition requisition = requisitionRepository.findById(draft.getId()).orElseThrow();

        assertThrows(InvalidRequestStateException.class, () -> purchaseOrderService.create(
                poRequest(requisition, activeSupplierId(), 1, "40000"), id("PRO-001")));
    }

    @Test
    void rejectsSecondPoForTheSameRequisition() {
        PurchaseRequisition requisition = approvedRequisition(2, "50000");
        purchaseOrderService.create(poRequest(requisition, activeSupplierId(), 2, "48500"), id("PRO-001"));

        assertThrows(InvalidRequestStateException.class, () -> purchaseOrderService.create(
                poRequest(requisition, activeSupplierId(), 2, "48500"), id("PRO-001")));
    }

    @Test
    void rejectsSupplierThatIsNotActive() {
        PurchaseRequisition requisition = approvedRequisition(1, "40000");
        Long pendingSupplierId = supplierRepository.findAll().stream()
                .filter(s -> s.getStatus().name().equals("PENDING_VERIFICATION"))
                .findFirst().orElseThrow().getId();

        assertThrows(BadRequestException.class, () -> purchaseOrderService.create(
                poRequest(requisition, pendingSupplierId, 1, "40000"), id("PRO-001")));
    }

    @Test
    void rejectsQuantityMoreThanRequested() {
        PurchaseRequisition requisition = approvedRequisition(2, "50000");

        assertThrows(BadRequestException.class, () -> purchaseOrderService.create(
                poRequest(requisition, activeSupplierId(), 3, "48500"), id("PRO-001")));
    }

    @Test
    void employeeCannotCreatePo() {
        PurchaseRequisition requisition = approvedRequisition(1, "40000");

        assertThrows(ForbiddenActionException.class, () -> purchaseOrderService.create(
                poRequest(requisition, activeSupplierId(), 1, "40000"), id("EMP-001")));
    }

    @Test
    void requesterCanViewTheirPoButAnotherEmployeeCannot() {
        PurchaseRequisition requisition = approvedRequisition(1, "40000");
        PurchaseOrderResponse po = purchaseOrderService.create(
                poRequest(requisition, activeSupplierId(), 1, "40000"), id("PRO-001"));

        assertThat(purchaseOrderService.getById(po.getId(), id("EMP-001")).getPoNumber())
                .isEqualTo(po.getPoNumber());
        assertThrows(ForbiddenActionException.class,
                () -> purchaseOrderService.getById(po.getId(), id("EMP-002")));
    }

    // ---------- helpers ----------

    /** Rahul creates a requisition; the test marks it APPROVED (the approval flow has its own tests). */
    private PurchaseRequisition approvedRequisition(int quantity, String unitPrice) {
        RequisitionResponse created = requisitionService.create(requisitionRequest(quantity, unitPrice), id("EMP-001"));
        PurchaseRequisition requisition = requisitionRepository.findById(created.getId()).orElseThrow();
        requisition.setStatus(RequisitionStatus.APPROVED);
        return requisitionRepository.saveAndFlush(requisition);
    }

    private CreatePurchaseOrderRequest poRequest(PurchaseRequisition requisition, Long supplierId,
                                                 int quantity, String unitPrice) {
        PoItemRequest line = new PoItemRequest();
        line.setRequisitionItemId(requisition.getItems().get(0).getId());
        line.setQuantity(BigDecimal.valueOf(quantity));
        line.setUnitPrice(new BigDecimal(unitPrice));

        CreatePurchaseOrderRequest request = new CreatePurchaseOrderRequest();
        request.setRequisitionId(requisition.getId());
        request.setSupplierId(supplierId);
        request.setExpectedDeliveryDate(LocalDate.now().plusDays(14));
        request.setPaymentTerms("Net 30");
        request.setItems(new ArrayList<>(List.of(line)));
        return request;
    }

    private RequisitionRequest requisitionRequest(int quantity, String unitPrice) {
        RequisitionItemRequest item = new RequisitionItemRequest();
        item.setItemName("Laptop");
        item.setQuantity(BigDecimal.valueOf(quantity));
        item.setEstimatedUnitPrice(new BigDecimal(unitPrice));

        RequisitionRequest request = new RequisitionRequest();
        request.setTitle("Laptops for the project team");
        request.setJustification("Required for the project team");
        request.setCategoryId(categoryRepository.findAll().stream()
                .filter(category -> category.getCode().equals("IT_HW"))
                .findFirst().orElseThrow().getId());
        request.setItems(List.of(item));
        return request;
    }

    private Long activeSupplierId() {
        return supplierRepository.findAll().stream()
                .filter(s -> s.getSupplierCode().equals("SUP-0001"))
                .findFirst().orElseThrow().getId();
    }

    private Long id(String employeeCode) {
        return userRepository.findByEmployeeCode(employeeCode).orElseThrow().getId();
    }
}