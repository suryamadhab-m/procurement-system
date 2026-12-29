package com.vidzai.procurement;

import com.vidzai.procurement.dto.AutoPoPlan;
import com.vidzai.procurement.dto.EvaluationRequest;
import com.vidzai.procurement.dto.PoMessageResponse;
import com.vidzai.procurement.dto.PurchaseOrderResponse;
import com.vidzai.procurement.dto.ReceiptLine;
import com.vidzai.procurement.dto.RequisitionItemRequest;
import com.vidzai.procurement.dto.RequisitionRequest;
import com.vidzai.procurement.dto.RequisitionResponse;
import com.vidzai.procurement.dto.SupplierScorecardResponse;
import com.vidzai.procurement.entity.AppSetting;
import com.vidzai.procurement.entity.PurchaseOrder;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.AppSettingRepository;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.NotificationRepository;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.service.PoMessageService;
import com.vidzai.procurement.service.PurchaseOrderLifecycleService;
import com.vidzai.procurement.service.PurchaseOrderService;
import com.vidzai.procurement.service.RequisitionService;
import com.vidzai.procurement.service.SidebarCountsService;
import com.vidzai.procurement.service.SupplierEvaluationService;
import com.vidzai.procurement.service.SupplierScorecardService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** PO chat between Procurement and the supplier, and the supplier scorecard with the low-rating review alert. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PoChatScorecardTest {

    @Autowired PoMessageService messageService;
    @Autowired SupplierScorecardService scorecardService;
    @Autowired SupplierEvaluationService evaluationService;
    @Autowired SidebarCountsService sidebarCountsService;
    @Autowired RequisitionService requisitionService;
    @Autowired PurchaseOrderService purchaseOrderService;
    @Autowired PurchaseOrderLifecycleService lifecycleService;
    @Autowired PurchaseRequisitionRepository requisitionRepository;
    @Autowired PurchaseOrderRepository purchaseOrderRepository;
    @Autowired SupplierRepository supplierRepository;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired NotificationRepository notificationRepository;
    @Autowired AppSettingRepository settingRepository;
    @Autowired EntityManager entityManager;

    // ---------- PO chat ----------

    @Test
    void procurementAndSupplierChatOnAPurchaseOrder() {
        PurchaseOrderResponse po = autoPoForApex(1);
        Long vikram = id("PRO-001");
        Long apex = id("SUPU-001");

        messageService.send(vikram, po.getId(), "Can you deliver by Friday?");
        entityManager.flush();
        assertThat(sidebarCountsService.counts(apex).unreadMessages()).isEqualTo(1);
        assertThat(notificationRepository.findByUser_IdOrderByCreatedAtDesc(apex))
                .anyMatch(n -> "PO_MESSAGE".equals(n.getType())
                        && "PURCHASE_ORDER".equals(n.getReferenceType())
                        && po.getId().equals(n.getReferenceId()));

        // The supplier opens the chat: sees the message, and it counts as read
        List<PoMessageResponse> seenBySupplier = messageService.thread(apex, po.getId());
        assertThat(seenBySupplier).hasSize(1);
        assertThat(seenBySupplier.get(0).mine()).isFalse();
        assertThat(seenBySupplier.get(0).fromSupplier()).isFalse();
        entityManager.flush();
        assertThat(sidebarCountsService.counts(apex).unreadMessages()).isZero();

        messageService.send(apex, po.getId(), "Yes, dispatching on Wednesday.");
        entityManager.flush();
        assertThat(notificationRepository.findByUser_IdOrderByCreatedAtDesc(vikram))
                .anyMatch(n -> "PO_MESSAGE".equals(n.getType()) && po.getId().equals(n.getReferenceId()));
        assertThat(sidebarCountsService.counts(vikram).unreadMessages()).isEqualTo(1);

        List<PoMessageResponse> seenByProcurement = messageService.thread(vikram, po.getId());
        assertThat(seenByProcurement).extracting(PoMessageResponse::body)
                .containsExactly("Can you deliver by Friday?", "Yes, dispatching on Wednesday.");
        assertThat(seenByProcurement.get(0).mine()).isTrue();
        assertThat(seenByProcurement.get(0).seen()).isTrue();          // the supplier has read it
        entityManager.flush();
        assertThat(sidebarCountsService.counts(vikram).unreadMessages()).isZero();
    }

    @Test
    void otherSuppliersAndEmployeesCannotOpenTheChat() {
        PurchaseOrderResponse po = autoPoForApex(1);
        assertThatThrownBy(() -> messageService.thread(id("SUPU-003"), po.getId()))     // Zenith, not its PO
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> messageService.send(id("EMP-001"), po.getId(), "Hello"))
                .isInstanceOf(ForbiddenActionException.class);
    }

    // ---------- Scorecard ----------

    @Test
    void scorecardCountsOrdersLateDeliveriesAndEvaluations() {
        Long apex = id("SUPU-001");
        SupplierScorecardResponse before = scorecardService.mine(apex);

        PurchaseOrderResponse po = autoPoForApex(1);
        PurchaseOrder entity = purchaseOrderRepository.findById(po.getId()).orElseThrow();
        entity.setExpectedDeliveryDate(LocalDate.now().minusDays(3));        // delivered 3 days late
        purchaseOrderRepository.saveAndFlush(entity);
        deliver(po, apex);
        evaluationService.evaluate(po.getId(), evaluation(4, 5, 4), id("PRO-001"));
        entityManager.flush();

        SupplierScorecardResponse after = scorecardService.forSupplier(id("PRO-001"), supplier("SUP-0001").getId());
        assertThat(after.supplierCode()).isEqualTo("SUP-0001");
        assertThat(after.ordersTotal()).isEqualTo(before.ordersTotal() + 1);
        assertThat(after.ordersDelivered()).isEqualTo(before.ordersDelivered() + 1);
        assertThat(after.lateDeliveries()).isEqualTo(before.lateDeliveries() + 1);
        assertThat(after.averageDelayDays()).isGreaterThan(BigDecimal.ZERO);
        assertThat(after.evaluations()).isEqualTo(before.evaluations() + 1);
        assertThat(after.recentEvaluations()).extracting(SupplierScorecardResponse.Evaluation::poNumber)
                .contains(po.getPoNumber());
        assertThat(after.onTimePercent()).isNotNull();
    }

    @Test
    void lowRatingAsksAdminToReviewTheSupplier() {
        // Review limit set to 4.5/5 so one poor evaluation is enough to cross it
        AppSetting limit = settingRepository.findById("SUPPLIER_REVIEW_RATING").orElseGet(AppSetting::new);
        limit.setKey("SUPPLIER_REVIEW_RATING");
        limit.setValue("4.5");
        settingRepository.saveAndFlush(limit);

        Long apex = id("SUPU-001");
        PurchaseOrderResponse po = autoPoForApex(1);
        deliver(po, apex);
        evaluationService.evaluate(po.getId(), evaluation(1, 1, 1), id("PRO-001"));
        entityManager.flush();

        assertThat(notificationRepository.findByUser_IdOrderByCreatedAtDesc(id("ADM-001")))
                .anyMatch(n -> "SUPPLIER_REVIEW_NEEDED".equals(n.getType()));
        SupplierScorecardResponse card = scorecardService.mine(apex);
        assertThat(card.underReview()).isTrue();
        assertThat(card.reviewRating()).isEqualByComparingTo("4.5");
    }

    @Test
    void onlyStaffWhoManageSuppliersSeeAnyScorecard() {
        Long apexId = supplier("SUP-0001").getId();
        assertThatThrownBy(() -> scorecardService.forSupplier(id("EMP-001"), apexId))
                .isInstanceOf(ForbiddenActionException.class);
        assertThatThrownBy(() -> scorecardService.forSupplier(id("SUPU-003"), apexId))
                .isInstanceOf(ForbiddenActionException.class);
        assertThat(scorecardService.forSupplier(id("FIN-001"), apexId).supplierName()).isNotBlank();
    }

    // ---------- helpers ----------

    private void deliver(PurchaseOrderResponse po, Long supplierUser) {
        lifecycleService.acceptBySupplier(po.getId(), supplierUser);
        lifecycleService.startProcessing(po.getId(), supplierUser);
        lifecycleService.markDispatched(po.getId(), supplierUser, "TRK-CHAT-1");
        ReceiptLine line = new ReceiptLine();
        line.setPoItemId(po.getItems().get(0).getId());
        line.setQuantityReceived(po.getItems().get(0).getQuantity());
        lifecycleService.receiveGoods(po.getId(), supplierUser, List.of(line));
        entityManager.flush();
    }

    private EvaluationRequest evaluation(int onTime, int quality, int price) {
        EvaluationRequest request = new EvaluationRequest();
        request.setOnTimeScore(onTime);
        request.setQualityScore(quality);
        request.setPriceScore(price);
        request.setRemarks("Test evaluation");
        return request;
    }

    private Supplier supplier(String code) {
        return supplierRepository.findAll().stream()
                .filter(s -> s.getSupplierCode().equals(code))
                .findFirst().orElseThrow();
    }

    private PurchaseOrderResponse autoPoForApex(int quantity) {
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

        RequisitionResponse created = requisitionService.create(request, id("EMP-001"));
        PurchaseRequisition requisition = requisitionRepository.findById(created.getId()).orElseThrow();
        requisition.setStatus(RequisitionStatus.APPROVED);
        requisition = requisitionRepository.saveAndFlush(requisition);

        Long itemId = requisition.getItems().get(0).getId();
        AutoPoPlan plan = new AutoPoPlan(supplier("SUP-0001"), Map.of(itemId, new BigDecimal("52000")), 5,
                new BigDecimal("86.31"), "Test plan");
        PurchaseOrderResponse po = purchaseOrderService.createAutomatic(requisition, plan, id("FIN-001"));
        entityManager.flush();
        return po;
    }

    private Long id(String employeeCode) {
        return userRepository.findByEmployeeCode(employeeCode).orElseThrow().getId();
    }
}
