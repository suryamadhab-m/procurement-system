package com.vidzai.procurement;

import com.vidzai.procurement.dto.AutoPoPlan;
import com.vidzai.procurement.dto.GoodsReturnResponse;
import com.vidzai.procurement.dto.PoItemResponse;
import com.vidzai.procurement.dto.PurchaseOrderResponse;
import com.vidzai.procurement.dto.ReceiptLine;
import com.vidzai.procurement.dto.RequisitionItemRequest;
import com.vidzai.procurement.dto.RequisitionRequest;
import com.vidzai.procurement.dto.RequisitionResponse;
import com.vidzai.procurement.dto.ReturnCreate;
import com.vidzai.procurement.dto.ReturnDecision;
import com.vidzai.procurement.entity.PurchaseOrder;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.PoStatusHistoryRepository;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import com.vidzai.procurement.repository.SupplierProductRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.service.AutoPurchaseOrderService;
import com.vidzai.procurement.service.GoodsReturnService;
import com.vidzai.procurement.service.PurchaseOrderLifecycleService;
import com.vidzai.procurement.service.PurchaseOrderService;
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
 * 1. A return answered with a replacement goes back into "still to deliver".
 * 2. A supplier can reject a sent PO; the automatic selection then picks another supplier.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ReplacementAndRejectTest {

    @Autowired GoodsReturnService returnService;
    @Autowired PurchaseOrderService purchaseOrderService;
    @Autowired PurchaseOrderLifecycleService lifecycleService;
    @Autowired AutoPurchaseOrderService autoPurchaseOrderService;
    @Autowired PurchaseOrderRepository purchaseOrderRepository;
    @Autowired PurchaseRequisitionRepository requisitionRepository;
    @Autowired PoStatusHistoryRepository historyRepository;
    @Autowired SupplierRepository supplierRepository;
    @Autowired SupplierProductRepository supplierProductRepository;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired EntityManager entityManager;

    // ---------- replacement ----------

    @Test
    void replacementGoesBackIntoStillToDeliver() {
        // 10 laptops ordered, 5 delivered, 1 of them damaged and returned for a replacement
        PurchaseOrderResponse po = dispatchedApexOrder(10);
        Long apex = id("SUPU-001");
        Long itemId = po.getItems().get(0).getId();
        assertThat(deliver(po, apex, 5).getStatus()).isEqualTo("PARTIALLY_DELIVERED");

        GoodsReturnResponse raised = returnService.raise(id("PRO-001"), po.getId(),
                new ReturnCreate(itemId, BigDecimal.ONE, "DAMAGED", "Screen cracked"));
        assertThat(stillToDeliver(po.getId())).isEqualByComparingTo("5");   // supplier has not answered yet

        returnService.respond(apex, raised.id(), new ReturnDecision("ACCEPT", "REPLACEMENT", null));
        entityManager.flush();
        assertThat(stillToDeliver(po.getId())).isEqualByComparingTo("6");   // 10 − (5 − 1)

        // Only 6 more can be delivered, and delivering them completes the order and closes the return
        assertThatThrownBy(() -> deliver(po, apex, 7)).isInstanceOf(BadRequestException.class);
        assertThat(deliver(po, apex, 6).getStatus()).isEqualTo("DELIVERED");
        entityManager.flush();
        GoodsReturnResponse settled = returnService.forPo(id("PRO-001"), po.getId()).get(0);
        assertThat(settled.status()).isEqualTo("CLOSED");
        assertThat(settled.closingNote()).isEqualTo("Replacement delivered");
        // All 10 good laptops are kept: 10 × 52,000 + 18% GST
        assertThat(returnService.keptValue(order(po.getId()))).isEqualByComparingTo("613600.00");
    }

    @Test
    void replacementOnAFullyDeliveredOrderReopensIt() {
        PurchaseOrderResponse po = dispatchedApexOrder(2);
        Long apex = id("SUPU-001");
        assertThat(deliver(po, apex, 2).getStatus()).isEqualTo("DELIVERED");

        GoodsReturnResponse raised = returnService.raise(id("PRO-001"), po.getId(),
                new ReturnCreate(po.getItems().get(0).getId(), BigDecimal.ONE, "WRONG_ITEM", null));
        returnService.respond(apex, raised.id(), new ReturnDecision("ACCEPT", "REPLACEMENT", null));
        entityManager.flush();

        PurchaseOrder reopened = order(po.getId());
        assertThat(reopened.getStatus().name()).isEqualTo("PARTIALLY_DELIVERED");
        assertThat(stillToDeliver(po.getId())).isEqualByComparingTo("1");
        assertThat(reopened.getDeliveredAt()).isNotNull();                    // first delivery date kept
    }

    @Test
    void creditNoteDoesNotAddAnythingToDeliver() {
        PurchaseOrderResponse po = dispatchedApexOrder(10);
        Long apex = id("SUPU-001");
        deliver(po, apex, 5);
        GoodsReturnResponse raised = returnService.raise(id("PRO-001"), po.getId(),
                new ReturnCreate(po.getItems().get(0).getId(), BigDecimal.ONE, "DAMAGED", null));
        returnService.respond(apex, raised.id(), new ReturnDecision("ACCEPT", "CREDIT_NOTE", "CN-9"));
        entityManager.flush();

        assertThat(stillToDeliver(po.getId())).isEqualByComparingTo("5");
        assertThat(returnService.forPo(id("PRO-001"), po.getId()).get(0).holdsValue()).isTrue();
    }

    // ---------- supplier rejects an order ----------

    @Test
    void supplierRejectsAndAnotherSupplierIsChosen() {
        PurchaseOrderResponse po = sentApexOrder(2);
        BigDecimal stockBefore = apexLaptopStock();                         // 2 already reserved

        PurchaseOrderResponse rejected = lifecycleService.rejectBySupplier(po.getId(), id("SUPU-001"),
                "  Stock is promised to another customer  ");
        assertThat(rejected.getStatus()).isEqualTo("CANCELLED");
        entityManager.flush();

        assertThat(apexLaptopStock()).isEqualByComparingTo(stockBefore.add(new BigDecimal("2")));
        PurchaseRequisition requisition = requisitionRepository.findById(po.getRequisitionId()).orElseThrow();
        assertThat(requisition.getStatus()).isEqualTo(RequisitionStatus.APPROVED);
        assertThat(historyRepository.findAll().stream()
                .anyMatch(h -> h.getPurchaseOrder().getId().equals(po.getId())
                        && "Rejected by supplier: Stock is promised to another customer".equals(h.getRemarks())))
                .isTrue();

        // What runs after commit: the automatic PO again, without Apex
        PurchaseOrderResponse next = autoPurchaseOrderService.generateFor(requisition.getId(), id("FIN-001"))
                .orElseThrow();
        assertThat(next.getSupplierCode()).isEqualTo("SUP-0005");           // Zenith, the only other laptop supplier
        assertThat(next.getStatus()).isEqualTo("SENT");
    }

    @Test
    void noOtherSupplierMeansProcurementCreatesItByHand() {
        PurchaseOrderResponse po = sentApexOrder(15);                        // only Apex has 15 laptops
        lifecycleService.rejectBySupplier(po.getId(), id("SUPU-001"), "Cannot deliver this month");
        entityManager.flush();

        assertThat(autoPurchaseOrderService.generateFor(po.getRequisitionId(), id("FIN-001"))).isEmpty();
        assertThat(requisitionRepository.findById(po.getRequisitionId()).orElseThrow().getStatus())
                .isEqualTo(RequisitionStatus.APPROVED);
    }

    @Test
    void rejectNeedsAReasonTheOwnSupplierAndASentOrder() {
        PurchaseOrderResponse po = sentApexOrder(1);
        assertThatThrownBy(() -> lifecycleService.rejectBySupplier(po.getId(), id("SUPU-001"), "   "))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> lifecycleService.rejectBySupplier(po.getId(), id("SUPU-003"), "Not ours"))
                .isInstanceOf(ResourceNotFoundException.class);              // Zenith: not its order

        lifecycleService.acceptBySupplier(po.getId(), id("SUPU-001"));
        assertThatThrownBy(() -> lifecycleService.rejectBySupplier(po.getId(), id("SUPU-001"), "Changed my mind"))
                .isInstanceOf(InvalidRequestStateException.class);           // already accepted
    }

    // ---------- helpers ----------

    private PurchaseOrderResponse deliver(PurchaseOrderResponse po, Long userId, int quantity) {
        ReceiptLine line = new ReceiptLine();
        line.setPoItemId(po.getItems().get(0).getId());
        line.setQuantityReceived(BigDecimal.valueOf(quantity));
        return lifecycleService.receiveGoods(po.getId(), userId, List.of(line));
    }

    private BigDecimal stillToDeliver(Long poId) {
        PurchaseOrderResponse po = purchaseOrderService.getById(poId, id("PRO-001"));
        PoItemResponse item = po.getItems().get(0);
        return item.getQuantity().subtract(item.getReceivedQuantity());
    }

    private PurchaseOrder order(Long poId) {
        return purchaseOrderRepository.findById(poId).orElseThrow();
    }

    private BigDecimal apexLaptopStock() {
        Long apex = supplierRepository.findAll().stream()
                .filter(s -> s.getSupplierCode().equals("SUP-0001")).findFirst().orElseThrow().getId();
        return supplierProductRepository.findBySupplier_IdAndItemNameIgnoreCaseAndActiveTrue(apex, "Laptop")
                .orElseThrow().getAvailableQty();
    }

    private PurchaseOrderResponse dispatchedApexOrder(int quantity) {
        PurchaseOrderResponse po = sentApexOrder(quantity);
        Long apex = id("SUPU-001");
        lifecycleService.acceptBySupplier(po.getId(), apex);
        lifecycleService.startProcessing(po.getId(), apex);
        lifecycleService.markDispatched(po.getId(), apex, "TRK-REP");
        entityManager.flush();
        return po;
    }

    private PurchaseOrderResponse sentApexOrder(int quantity) {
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

        RequisitionResponse created = purchaseRequisitionFor(request);
        PurchaseRequisition requisition = requisitionRepository.findById(created.getId()).orElseThrow();
        requisition.setStatus(RequisitionStatus.APPROVED);
        requisition = requisitionRepository.saveAndFlush(requisition);

        Long itemId = requisition.getItems().get(0).getId();
        AutoPoPlan plan = new AutoPoPlan(supplierRepository.findAll().stream()
                .filter(s -> s.getSupplierCode().equals("SUP-0001")).findFirst().orElseThrow(),
                Map.of(itemId, new BigDecimal("52000")), 5, new BigDecimal("86.31"), "Test plan");
        PurchaseOrderResponse po = purchaseOrderService.createAutomatic(requisition, plan, id("FIN-001"));
        entityManager.flush();
        return po;
    }

    @Autowired com.vidzai.procurement.service.RequisitionService requisitionService;

    private RequisitionResponse purchaseRequisitionFor(RequisitionRequest request) {
        return requisitionService.create(request, id("EMP-001"));
    }

    private Long id(String employeeCode) {
        return userRepository.findByEmployeeCode(employeeCode).orElseThrow().getId();
    }
}
