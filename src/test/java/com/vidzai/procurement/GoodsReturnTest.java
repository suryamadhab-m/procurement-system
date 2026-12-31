package com.vidzai.procurement;

import com.vidzai.procurement.dto.AutoPoPlan;
import com.vidzai.procurement.dto.GoodsReturnResponse;
import com.vidzai.procurement.dto.InvoiceCreate;
import com.vidzai.procurement.dto.PurchaseOrderResponse;
import com.vidzai.procurement.dto.ReceiptLine;
import com.vidzai.procurement.dto.RequisitionItemRequest;
import com.vidzai.procurement.dto.RequisitionRequest;
import com.vidzai.procurement.dto.RequisitionResponse;
import com.vidzai.procurement.dto.ReturnCreate;
import com.vidzai.procurement.dto.ReturnDecision;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.service.GoodsReturnService;
import com.vidzai.procurement.service.InvoiceService;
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
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Inspection and returns: reject goods after delivery, supplier answers, invoices and PO closing respect it. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class GoodsReturnTest {

    @Autowired GoodsReturnService returnService;
    @Autowired InvoiceService invoiceService;
    @Autowired RequisitionService requisitionService;
    @Autowired PurchaseOrderService purchaseOrderService;
    @Autowired PurchaseOrderLifecycleService lifecycleService;
    @Autowired PurchaseRequisitionRepository requisitionRepository;
    @Autowired SupplierRepository supplierRepository;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired EntityManager entityManager;

    @Test
    void creditNoteReturnLowersWhatTheSupplierCanInvoice() {
        PurchaseOrderResponse po = deliveredApexOrder(2);            // 2 laptops × 52,000 + 18% = 1,22,720
        Long apex = id("SUPU-001");

        GoodsReturnResponse raised = returnService.raise(id("PRO-001"), po.getId(), damaged(po, "1"));
        assertThat(raised.status()).isEqualTo("REQUESTED");
        assertThat(raised.returnNumber()).startsWith("RET-");
        assertThat(raised.value()).isEqualByComparingTo("61360.00");

        GoodsReturnResponse answered = returnService.respond(apex, raised.id(),
                new ReturnDecision("ACCEPT", "CREDIT_NOTE", "Credit note CN-1 issued"));
        assertThat(answered.status()).isEqualTo("ACCEPTED");
        assertThat(answered.resolution()).isEqualTo("CREDIT_NOTE");
        entityManager.flush();

        // Only the one good laptop can be invoiced now
        assertThatThrownBy(() -> invoiceService.submit(apex,
                new InvoiceCreate(po.getId(), "APX-R1", LocalDate.now(), new BigDecimal("122720.00"))))
                .isInstanceOf(BadRequestException.class);
        assertThat(invoiceService.submit(apex,
                new InvoiceCreate(po.getId(), "APX-R2", LocalDate.now(), new BigDecimal("61360.00"))).status())
                .isEqualTo("SUBMITTED");
    }

    @Test
    void cannotReturnMoreThanWasReceived() {
        PurchaseOrderResponse po = deliveredApexOrder(1);
        assertThatThrownBy(() -> returnService.raise(id("PRO-001"), po.getId(), damaged(po, "2")))
                .isInstanceOf(BadRequestException.class);

        returnService.raise(id("PRO-001"), po.getId(), damaged(po, "1"));
        assertThatThrownBy(() -> returnService.raise(id("PRO-001"), po.getId(), damaged(po, "1")))
                .isInstanceOf(BadRequestException.class);                // already returned
    }

    @Test
    void openReturnBlocksClosingThePoUntilSettled() {
        PurchaseOrderResponse po = deliveredApexOrder(1);
        GoodsReturnResponse raised = returnService.raise(id("PRO-001"), po.getId(), damaged(po, "1"));
        entityManager.flush();

        assertThatThrownBy(() -> lifecycleService.closePo(po.getId(), id("PRO-001")))
                .isInstanceOf(InvalidRequestStateException.class);
        assertThatThrownBy(() -> returnService.close(id("PRO-001"), raised.id(), "too early"))
                .isInstanceOf(InvalidRequestStateException.class);      // supplier has not answered yet

        GoodsReturnResponse accepted = returnService.respond(id("SUPU-001"), raised.id(),
                new ReturnDecision("ACCEPT", "REPLACEMENT", null));
        assertThat(accepted.holdsValue()).isFalse();                     // the laptop is "still to deliver" instead
        entityManager.flush();
        assertThatThrownBy(() -> lifecycleService.closePo(po.getId(), id("PRO-001")))
                .isInstanceOf(InvalidRequestStateException.class);      // replacement not delivered yet

        // The replacement arrives like any delivery; the return closes itself
        ReceiptLine line = new ReceiptLine();
        line.setPoItemId(po.getItems().get(0).getId());
        line.setQuantityReceived(BigDecimal.ONE);
        assertThat(lifecycleService.receiveGoods(po.getId(), id("PRO-001"), List.of(line)).getStatus())
                .isEqualTo("DELIVERED");
        entityManager.flush();
        GoodsReturnResponse closed = returnService.forPo(id("PRO-001"), po.getId()).get(0);
        assertThat(closed.status()).isEqualTo("CLOSED");
        assertThat(closed.holdsValue()).isFalse();

        assertThat(lifecycleService.closePo(po.getId(), id("PRO-001")).getStatus()).isEqualTo("CLOSED");
    }

    @Test
    void returnsNeedDeliveryAndOnlyTheOwnSupplierCanAnswer() {
        PurchaseOrderResponse sent = autoPoForApex(1);                   // not delivered yet
        assertThatThrownBy(() -> returnService.raise(id("PRO-001"), sent.getId(), damaged(sent, "1")))
                .isInstanceOf(InvalidRequestStateException.class);

        PurchaseOrderResponse po = deliveredApexOrder(1);
        GoodsReturnResponse raised = returnService.raise(id("PRO-001"), po.getId(), damaged(po, "1"));
        assertThatThrownBy(() -> returnService.respond(id("SUPU-003"), raised.id(),
                new ReturnDecision("ACCEPT", "REPLACEMENT", null)))
                .isInstanceOf(ResourceNotFoundException.class);          // Zenith: not its order
        assertThatThrownBy(() -> returnService.respond(id("SUPU-001"), raised.id(),
                new ReturnDecision("DISPUTE", null, " ")))
                .isInstanceOf(BadRequestException.class);                // a dispute needs a reason
        assertThat(returnService.forSupplierOrder(id("SUPU-001"), po.getId())).hasSize(1);
    }

    // ---------- helpers ----------

    private ReturnCreate damaged(PurchaseOrderResponse po, String quantity) {
        return new ReturnCreate(po.getItems().get(0).getId(), new BigDecimal(quantity), "DAMAGED", "Screen cracked");
    }

    private PurchaseOrderResponse deliveredApexOrder(int quantity) {
        PurchaseOrderResponse po = autoPoForApex(quantity);
        Long apex = id("SUPU-001");
        lifecycleService.acceptBySupplier(po.getId(), apex);
        lifecycleService.startProcessing(po.getId(), apex);
        lifecycleService.markDispatched(po.getId(), apex, "TRK-RET");
        ReceiptLine line = new ReceiptLine();
        line.setPoItemId(po.getItems().get(0).getId());
        line.setQuantityReceived(BigDecimal.valueOf(quantity));
        lifecycleService.receiveGoods(po.getId(), apex, List.of(line));
        entityManager.flush();
        return po;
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
        AutoPoPlan plan = new AutoPoPlan(supplierRepository.findAll().stream()
                .filter(s -> s.getSupplierCode().equals("SUP-0001")).findFirst().orElseThrow(),
                Map.of(itemId, new BigDecimal("52000")), 5, new BigDecimal("86.31"), "Test plan");
        PurchaseOrderResponse po = purchaseOrderService.createAutomatic(requisition, plan, id("FIN-001"));
        entityManager.flush();
        return po;
    }

    private Long id(String employeeCode) {
        return userRepository.findByEmployeeCode(employeeCode).orElseThrow().getId();
    }
}
