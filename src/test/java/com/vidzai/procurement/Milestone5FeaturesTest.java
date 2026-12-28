package com.vidzai.procurement;

import com.vidzai.procurement.dto.AutoPoPlan;
import com.vidzai.procurement.dto.ComplaintCreate;
import com.vidzai.procurement.dto.ComplaintResponse;
import com.vidzai.procurement.dto.ExitRequestCreate;
import com.vidzai.procurement.dto.InvoiceCreate;
import com.vidzai.procurement.dto.InvoicePaymentRequest;
import com.vidzai.procurement.dto.InvoiceResponse;
import com.vidzai.procurement.dto.PurchaseOrderResponse;
import com.vidzai.procurement.dto.ReceiptLine;
import com.vidzai.procurement.dto.RequisitionItemRequest;
import com.vidzai.procurement.dto.RequisitionRequest;
import com.vidzai.procurement.dto.RequisitionResponse;
import com.vidzai.procurement.dto.SupplierExitResponse;
import com.vidzai.procurement.dto.SupplierStatusRequest;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.SupplierStatus;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import com.vidzai.procurement.repository.SupplierProductRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.service.ComplaintService;
import com.vidzai.procurement.service.InvoiceService;
import com.vidzai.procurement.service.PurchaseOrderLifecycleService;
import com.vidzai.procurement.service.PurchaseOrderService;
import com.vidzai.procurement.service.RequisitionService;
import com.vidzai.procurement.service.SupplierExitService;
import com.vidzai.procurement.service.SupplierService;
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

/** Milestone 5: Admin approves suppliers, supplier exit, complaint box, invoices and payments. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class Milestone5FeaturesTest {

    @Autowired SupplierService supplierService;
    @Autowired SupplierExitService exitService;
    @Autowired ComplaintService complaintService;
    @Autowired InvoiceService invoiceService;
    @Autowired RequisitionService requisitionService;
    @Autowired PurchaseOrderService purchaseOrderService;
    @Autowired PurchaseOrderLifecycleService lifecycleService;
    @Autowired PurchaseRequisitionRepository requisitionRepository;
    @Autowired SupplierRepository supplierRepository;
    @Autowired SupplierProductRepository supplierProductRepository;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired EntityManager entityManager;

    // ---------- 1. Admin approves suppliers ----------

    @Test
    void onlyAdminCanApproveANewSupplier() {
        Supplier nova = supplier("SUP-0004");                        // seeded as PENDING_VERIFICATION
        assertThat(nova.getStatus()).isEqualTo(SupplierStatus.PENDING_VERIFICATION);

        assertThatThrownBy(() -> supplierService.changeStatus(nova.getId(), status("ACTIVE", null), id("PRO-001")))
                .isInstanceOf(ForbiddenActionException.class);

        assertThat(supplierService.changeStatus(nova.getId(), status("ACTIVE", null), id("ADM-001")).getStatus())
                .isEqualTo(SupplierStatus.ACTIVE);
    }

    @Test
    void procurementCanStillSuspendAnActiveSupplier() {
        Supplier kalinga = supplier("SUP-0002");
        assertThat(supplierService.changeStatus(kalinga.getId(), status("SUSPENDED", "Late deliveries"), id("PRO-001"))
                .getStatus()).isEqualTo(SupplierStatus.SUSPENDED);
    }

    // ---------- 2. Supplier ends the partnership ----------

    @Test
    void adminApprovesAnExitAndTheSupplierBecomesInactive() {
        Long zenithLogin = id("SUPU-003");
        SupplierExitResponse request = exitService.requestExit(zenithLogin,
                new ExitRequestCreate("Closing our Odisha branch", LocalDate.now().plusDays(30)));
        assertThat(request.status()).isEqualTo("PENDING");

        // a second pending request is refused
        assertThatThrownBy(() -> exitService.requestExit(zenithLogin,
                new ExitRequestCreate("Again", LocalDate.now().plusDays(30))))
                .isInstanceOf(InvalidRequestStateException.class);

        // rejecting needs a note
        assertThatThrownBy(() -> exitService.reject(id("ADM-001"), request.id(), " "))
                .isInstanceOf(BadRequestException.class);

        SupplierExitResponse approved = exitService.approve(id("ADM-001"), request.id(), "Thank you");
        entityManager.flush();
        assertThat(approved.status()).isEqualTo("APPROVED");

        Supplier zenith = supplier("SUP-0005");
        assertThat(zenith.getStatus()).isEqualTo(SupplierStatus.INACTIVE);
        assertThat(supplierProductRepository.findBySupplier_IdAndActiveTrue(zenith.getId())).isEmpty();
    }

    @Test
    void exitCannotBeApprovedWhileOrdersAreOpen() {
        autoPoForApex(1);                                             // SENT = open
        SupplierExitResponse request = exitService.requestExit(id("SUPU-001"),
                new ExitRequestCreate("Changing business", LocalDate.now().plusDays(10)));

        assertThat(request.openOrders()).isEqualTo(1);
        assertThatThrownBy(() -> exitService.approve(id("ADM-001"), request.id(), null))
                .isInstanceOf(InvalidRequestStateException.class)
                .hasMessageContaining("open order");
    }

    // ---------- 3. Complaint box ----------

    @Test
    void deliveryComplaintGoesToProcurementAndIsClosedByTheEmployee() {
        ComplaintResponse raised = complaintService.create(id("EMP-001"),
                new ComplaintCreate("DELIVERY", "Laptop arrived late", "Expected on Monday, came on Friday", null));
        assertThat(raised.complaintNumber()).startsWith("CMP-");
        assertThat(raised.handlerRole()).isEqualTo("PROCUREMENT_OFFICER");

        // Procurement sees it, Finance does not
        assertThat(complaintService.list(id("PRO-001"))).extracting(ComplaintResponse::id).contains(raised.id());
        assertThat(complaintService.list(id("FIN-001"))).extracting(ComplaintResponse::id).doesNotContain(raised.id());
        assertThat(complaintService.waitingFor(id("PRO-001"))).isGreaterThanOrEqualTo(1);

        // Finance cannot resolve it
        assertThatThrownBy(() -> complaintService.resolve(id("FIN-001"), raised.id(), "Done"))
                .isInstanceOf(RuntimeException.class);

        complaintService.start(id("PRO-001"), raised.id());
        assertThat(complaintService.resolve(id("PRO-001"), raised.id(), "Spoke to the courier").status())
                .isEqualTo("RESOLVED");
        assertThat(complaintService.close(id("EMP-001"), raised.id()).status()).isEqualTo("CLOSED");
    }

    @Test
    void paymentComplaintFromASupplierGoesToFinance() {
        ComplaintResponse raised = complaintService.create(id("SUPU-001"),
                new ComplaintCreate("PAYMENT", "Payment delayed", "Invoice APX-1 is past due", null));
        assertThat(raised.handlerRole()).isEqualTo("FINANCE");
        assertThat(raised.fromSupplier()).isTrue();
        assertThat(complaintService.list(id("FIN-001"))).extracting(ComplaintResponse::id).contains(raised.id());
        // another supplier cannot see it
        assertThat(complaintService.list(id("SUPU-003"))).extracting(ComplaintResponse::id).doesNotContain(raised.id());
    }

    // ---------- 4. Invoices and payments ----------

    @Test
    void supplierInvoicesDeliveredGoodsAndFinancePays() {
        PurchaseOrderResponse po = autoPoForApex(2);
        Long apex = id("SUPU-001");
        lifecycleService.acceptBySupplier(po.getId(), apex);
        lifecycleService.startProcessing(po.getId(), apex);
        lifecycleService.markDispatched(po.getId(), apex, "TRK123");
        lifecycleService.receiveGoods(po.getId(), apex, List.of(line(po, "1")));   // 1 of 2 laptops
        entityManager.flush();

        // 1 laptop = 52,000 + 18% GST = 61,360. More than that is refused.
        assertThatThrownBy(() -> invoiceService.submit(apex,
                new InvoiceCreate(po.getId(), "APX-001", LocalDate.now(), new BigDecimal("70000"))))
                .isInstanceOf(BadRequestException.class);

        InvoiceResponse invoice = invoiceService.submit(apex,
                new InvoiceCreate(po.getId(), "APX-001", LocalDate.now(), new BigDecimal("61360.00")));
        assertThat(invoice.status()).isEqualTo("SUBMITTED");
        assertThat(invoice.receivedValue()).isEqualByComparingTo("61360.00");
        assertThat(invoice.dueDate()).isEqualTo(LocalDate.now().plusDays(30));       // NET_30
        assertThat(invoiceService.toProcessCount()).isGreaterThanOrEqualTo(1);

        assertThat(invoiceService.approve(id("FIN-001"), invoice.id(), null).status()).isEqualTo("APPROVED");
        InvoiceResponse paid = invoiceService.pay(id("FIN-001"), invoice.id(),
                new InvoicePaymentRequest("NEFT", "UTR2026000001", LocalDate.now()));
        assertThat(paid.status()).isEqualTo("PAID");
        assertThat(paid.paymentMethod()).isEqualTo("NEFT");
        assertThat(invoiceService.myInvoices(apex)).extracting(InvoiceResponse::status).contains("PAID");
    }

    @Test
    void invoiceIsRefusedBeforeDelivery() {
        PurchaseOrderResponse po = autoPoForApex(1);                  // still SENT
        assertThatThrownBy(() -> invoiceService.submit(id("SUPU-001"),
                new InvoiceCreate(po.getId(), "APX-002", LocalDate.now(), new BigDecimal("1000"))))
                .isInstanceOf(InvalidRequestStateException.class);
    }

    // ---------- helpers ----------

    private SupplierStatusRequest status(String status, String remarks) {
        SupplierStatusRequest request = new SupplierStatusRequest();
        request.setStatus(status);
        request.setRemarks(remarks);
        return request;
    }

    private Supplier supplier(String code) {
        return supplierRepository.findAll().stream()
                .filter(s -> s.getSupplierCode().equals(code))
                .findFirst().orElseThrow();
    }

    private ReceiptLine line(PurchaseOrderResponse po, String quantity) {
        ReceiptLine line = new ReceiptLine();
        line.setPoItemId(po.getItems().get(0).getId());
        line.setQuantityReceived(new BigDecimal(quantity));
        return line;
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
