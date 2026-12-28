
package com.vidzai.procurement;

import com.vidzai.procurement.dto.*;
import com.vidzai.procurement.entity.*;
import com.vidzai.procurement.exception.*;
import com.vidzai.procurement.repository.*;
import com.vidzai.procurement.service.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PurchaseOrderLifecycleServiceTest {
    @Autowired PurchaseOrderLifecycleService lifecycleService;
    @Autowired PurchaseOrderService purchaseOrderService;
    @Autowired RequisitionService requisitionService;
    @Autowired SupplierEvaluationService evaluationService;
    @Autowired SupplierOrdersService supplierOrdersService;

    @Autowired PurchaseOrderRepository purchaseOrderRepository;
    @Autowired PurchaseRequisitionRepository requisitionRepository;
    @Autowired SupplierRepository supplierRepository;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @MockitoBean BudgetService budgetService;

    private Long procurementUserId() {
        return userRepository.findByEmployeeCode("PRO-001")
                .orElseThrow().getId();
    }

    private Long supplierUserId() {
        return userRepository.findByEmployeeCode("SUPU-001")
                .orElseThrow().getId();
    }

    private Long anotherSupplierUserId() {
        return userRepository.findByEmployeeCode("SUPU-002")
                .orElseThrow().getId();
    }

    private Long employeeId() {
        return userRepository.findByEmployeeCode("EMP-001")
                .orElseThrow().getId();
    }

    private Long activeSupplierId() {
        return supplierRepository.findAll().stream()
                .filter(s -> s.getSupplierCode().equals("SUP-0001"))
                .findFirst().orElseThrow().getId();
    }

    private PurchaseRequisition approvedRequisition(int quantity) {
        RequisitionItemRequest item = new RequisitionItemRequest();
        item.setItemName("Laptop");
        item.setQuantity(BigDecimal.valueOf(quantity));
        item.setEstimatedUnitPrice(new BigDecimal("50000"));

        RequisitionRequest request = new RequisitionRequest();
        request.setTitle("Laptops for project team");
        request.setJustification("Required for project team");
        request.setCategoryId(categoryRepository.findAll().stream()
                .filter(c -> c.getCode().equals("IT_HW"))
                .findFirst().orElseThrow().getId());
        request.setItems(List.of(item));

        RequisitionResponse created =
                requisitionService.create(request, employeeId());

        PurchaseRequisition requisition =
                requisitionRepository.findById(created.getId()).orElseThrow();

        requisition.setStatus(RequisitionStatus.APPROVED);
        return requisitionRepository.saveAndFlush(requisition);
    }

    private PurchaseOrderResponse createPo(int quantity) {
        PurchaseRequisition requisition = approvedRequisition(quantity);

        PoItemRequest line = new PoItemRequest();
        line.setRequisitionItemId(requisition.getItems().get(0).getId());
        line.setQuantity(BigDecimal.valueOf(quantity));
        line.setUnitPrice(new BigDecimal("48500"));

        CreatePurchaseOrderRequest request = new CreatePurchaseOrderRequest();
        request.setRequisitionId(requisition.getId());
        request.setSupplierId(activeSupplierId());
        request.setExpectedDeliveryDate(LocalDate.now().plusDays(14));
        request.setPaymentTerms("Net 30");
        request.setItems(new ArrayList<>(List.of(line)));

        return purchaseOrderService.create(request, procurementUserId());
    }

    private Long poItemId(Long poId) {
        return purchaseOrderRepository.findById(poId).orElseThrow()
                .getItems().get(0).getId();
    }

    private ReceiptLine receipt(Long itemId, int quantity) {
        ReceiptLine line = new ReceiptLine();
        line.setPoItemId(itemId);
        line.setQuantityReceived(BigDecimal.valueOf(quantity));
        return line;
    }

    private EvaluationRequest evaluationRequest() {
        EvaluationRequest request = new EvaluationRequest();
        request.setOnTimeScore(5);
        request.setQualityScore(4);
        request.setPriceScore(5);
        request.setRemarks("Good supplier performance");
        return request;
    }

    @Test
    void completesFullPurchaseOrderLifecycleAndConsumesBudget() {
        PurchaseOrderResponse created = createPo(5);
        Long poId = created.getId();
        Long userId = procurementUserId();

        lifecycleService.sendPo(poId, userId);
        assertThat(purchaseOrderRepository.findById(poId).orElseThrow()
                .getStatus()).isEqualTo(PoStatus.SENT);

        lifecycleService.confirmPo(poId, userId);
        assertThat(purchaseOrderRepository.findById(poId).orElseThrow()
                .getStatus()).isEqualTo(PoStatus.CONFIRMED);

        lifecycleService.receiveGoods(
                poId, userId, List.of(receipt(poItemId(poId), 5)));

        assertThat(purchaseOrderRepository.findById(poId).orElseThrow()
                .getStatus()).isEqualTo(PoStatus.DELIVERED);

        PurchaseOrder po = purchaseOrderRepository.findById(poId).orElseThrow();
        Long departmentId = po.getRequisition().getDepartment().getId();
        BigDecimal requisitionTotal = po.getRequisition().getTotalAmount();
        BigDecimal poTotal = po.getGrandTotal();

        lifecycleService.closePo(poId, userId);

        assertThat(purchaseOrderRepository.findById(poId).orElseThrow()
                .getStatus()).isEqualTo(PoStatus.CLOSED);

        verify(budgetService).consume(
                departmentId, requisitionTotal, poTotal);
    }

    @Test
    void supportsPartialDeliveryFollowedByFullDelivery() {
        PurchaseOrderResponse created = createPo(5);
        Long poId = created.getId();
        Long userId = procurementUserId();
        Long itemId = poItemId(poId);

        lifecycleService.sendPo(poId, userId);
        lifecycleService.confirmPo(poId, userId);

        lifecycleService.receiveGoods(
                poId, userId, List.of(receipt(itemId, 2)));

        assertThat(purchaseOrderRepository.findById(poId).orElseThrow()
                .getStatus()).isEqualTo(PoStatus.PARTIALLY_DELIVERED);

        lifecycleService.receiveGoods(
                poId, userId, List.of(receipt(itemId, 3)));

        assertThat(purchaseOrderRepository.findById(poId).orElseThrow()
                .getStatus()).isEqualTo(PoStatus.DELIVERED);
    }

    @Test
    void supplierCanCompleteOrderFlowAndCannotDispatchBeforeProcessing() {
        PurchaseOrderResponse created = createPo(5);
        Long poId = created.getId();
        Long supplierId = supplierUserId();
        Long itemId = poItemId(poId);

        lifecycleService.sendPo(poId, procurementUserId());

        assertThrows(InvalidRequestStateException.class,
                () -> supplierOrdersService.dispatch(supplierId, poId, "TRACK-123"));

        supplierOrdersService.accept(supplierId, poId);
        PurchaseOrder accepted = purchaseOrderRepository.findById(poId).orElseThrow();
        assertThat(accepted.getStatus()).isEqualTo(PoStatus.CONFIRMED);
        assertThat(accepted.getSupplierConfirmedAt()).isNotNull();

        supplierOrdersService.startProcessing(supplierId, poId);
        supplierOrdersService.dispatch(supplierId, poId, "TRACK-123");
        assertThat(purchaseOrderRepository.findById(poId).orElseThrow().getStatus())
                .isEqualTo(PoStatus.DISPATCHED);

        supplierOrdersService.recordDeliveries(
                supplierId, poId, List.of(receipt(itemId, 2)));
        assertThat(purchaseOrderRepository.findById(poId).orElseThrow().getStatus())
                .isEqualTo(PoStatus.PARTIALLY_DELIVERED);

        supplierOrdersService.recordDeliveries(
                supplierId, poId, List.of(receipt(itemId, 3)));
        assertThat(purchaseOrderRepository.findById(poId).orElseThrow().getStatus())
                .isEqualTo(PoStatus.DELIVERED);
    }

    @Test
    void rejectsReceiptQuantityGreaterThanOrderedQuantity() {
        PurchaseOrderResponse created = createPo(5);
        Long poId = created.getId();
        Long userId = procurementUserId();

        lifecycleService.sendPo(poId, userId);
        lifecycleService.confirmPo(poId, userId);

        assertThrows(BadRequestException.class, () ->
                lifecycleService.receiveGoods(
                        poId, userId,
                        List.of(receipt(poItemId(poId), 6))));
    }

    @Test
    void cancellationReturnsRequisitionToApproved() {
        PurchaseOrderResponse created = createPo(5);
        Long poId = created.getId();

        PurchaseOrder po = purchaseOrderRepository.findById(poId).orElseThrow();
        Long requisitionId = po.getRequisition().getId();

        lifecycleService.cancelPo(
                poId, procurementUserId(), "Order no longer required");

        assertThat(purchaseOrderRepository.findById(poId).orElseThrow()
                .getStatus()).isEqualTo(PoStatus.CANCELLED);

        assertThat(requisitionRepository.findById(requisitionId).orElseThrow()
                .getStatus()).isEqualTo(RequisitionStatus.APPROVED);
    }

    @Test
    void rejectsClosingPurchaseOrderBeforeDelivery() {
        PurchaseOrderResponse created = createPo(5);

        lifecycleService.sendPo(created.getId(), procurementUserId());

        assertThrows(InvalidRequestStateException.class, () ->
                lifecycleService.closePo(created.getId(), procurementUserId()));
    }

    @Test
    void rejectsSecondSupplierEvaluationForSamePurchaseOrder() {
        PurchaseOrderResponse created = createPo(5);
        Long poId = created.getId();
        Long userId = procurementUserId();

        lifecycleService.sendPo(poId, userId);
        lifecycleService.confirmPo(poId, userId);
        lifecycleService.receiveGoods(
                poId, userId, List.of(receipt(poItemId(poId), 5)));

        evaluationService.evaluate(poId, evaluationRequest(), userId);

        assertThrows(DuplicateResourceException.class, () ->
                evaluationService.evaluate(
                        poId, evaluationRequest(), userId));
    }

    @Test
    void rejectsReminderForClosedPurchaseOrder() {
        PurchaseOrderResponse created = createPo(5);
        Long poId = created.getId();
        Long userId = procurementUserId();

        lifecycleService.sendPo(poId, userId);
        lifecycleService.confirmPo(poId, userId);
        lifecycleService.receiveGoods(
                poId, userId, List.of(receipt(poItemId(poId), 5)));
        lifecycleService.closePo(poId, userId);

        assertThrows(InvalidRequestStateException.class, () ->
                lifecycleService.sendReminder(poId, userId));
    }
    @Test
    void supplierCanStartProcessingConfirmedPurchaseOrder() {

        PurchaseOrderResponse created = createPo(2);
        Long poId = created.getId();

        // Procurement sends and confirms the purchase order
        lifecycleService.sendPo(poId, procurementUserId());
        lifecycleService.confirmPo(poId, procurementUserId());

        // The linked supplier starts processing
        lifecycleService.startProcessing(poId, supplierUserId());

        PurchaseOrder updated = purchaseOrderRepository.findById(poId)
                .orElseThrow();

        assertThat(updated.getStatus()).isEqualTo(PoStatus.PROCESSING);
    }
    @Test
    void supplierCanDispatchProcessingPurchaseOrder() {

        PurchaseOrderResponse created = createPo(2);
        Long poId = created.getId();

        lifecycleService.sendPo(poId, procurementUserId());
        lifecycleService.confirmPo(poId, procurementUserId());
        lifecycleService.startProcessing(poId, supplierUserId());

        lifecycleService.markDispatched(
                poId, supplierUserId(), "TRACK-123"
        );

        PurchaseOrder updated = purchaseOrderRepository.findById(poId)
                .orElseThrow();

        assertThat(updated.getStatus()).isEqualTo(PoStatus.DISPATCHED);
        assertThat(updated.getTrackingReference()).isEqualTo("TRACK-123");
        assertThat(updated.getDispatchedAt()).isNotNull();
    }
    @Test
    void anotherSupplierCannotStartProcessingPurchaseOrder() {

        PurchaseOrderResponse created = createPo(2);
        Long poId = created.getId();

        lifecycleService.sendPo(poId, procurementUserId());
        lifecycleService.confirmPo(poId, procurementUserId());

        assertThrows(
                ResourceNotFoundException.class,
                () -> lifecycleService.startProcessing(
                        poId, anotherSupplierUserId()
                )
        );
    }
    @Test
    void supplierCannotDispatchBeforeProcessing() {

        PurchaseOrderResponse created = createPo(2);
        Long poId = created.getId();

        lifecycleService.sendPo(poId, procurementUserId());
        lifecycleService.confirmPo(poId, procurementUserId());

        assertThrows(
                InvalidRequestStateException.class,
                () -> lifecycleService.markDispatched(
                        poId, supplierUserId(), "TRACK-123"
                )
        );
    }
}
