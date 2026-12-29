package com.vidzai.procurement;

import com.vidzai.procurement.dto.QuoteSubmit;
import com.vidzai.procurement.dto.RequisitionItemRequest;
import com.vidzai.procurement.dto.RequisitionRequest;
import com.vidzai.procurement.dto.RequisitionResponse;
import com.vidzai.procurement.dto.RfqCreate;
import com.vidzai.procurement.dto.RfqResponse;
import com.vidzai.procurement.dto.SupplierQuoteResponse;
import com.vidzai.procurement.entity.PoStatus;
import com.vidzai.procurement.entity.PurchaseOrder;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.service.RfqService;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** RFQ: invite suppliers, sealed quotes, compare, award → PO sent with the quoted prices. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RfqTest {

    @Autowired RfqService rfqService;
    @Autowired RequisitionService requisitionService;
    @Autowired PurchaseRequisitionRepository requisitionRepository;
    @Autowired PurchaseOrderRepository purchaseOrderRepository;
    @Autowired SupplierRepository supplierRepository;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired EntityManager entityManager;

    @Test
    void lowestQuoteIsAwardedAndBecomesASentPo() {
        PurchaseRequisition pr = approvedRequisition();
        RfqResponse rfq = rfqService.create(id("PRO-001"), invite(pr, "SUP-0001", "SUP-0005"));
        assertThat(rfq.status()).isEqualTo("OPEN");
        assertThat(rfq.invited()).isEqualTo(2);
        entityManager.flush();

        Long itemId = pr.getItems().get(0).getId();
        rfqService.submit(id("SUPU-001"), myQuote("SUPU-001").quoteId(), quote(itemId, "800", 5));   // Apex
        rfqService.submit(id("SUPU-003"), myQuote("SUPU-003").quoteId(), quote(itemId, "750", 9));   // Zenith
        entityManager.flush();

        RfqResponse compared = rfqService.get(id("PRO-001"), rfq.id());
        RfqResponse.Quote apex = quoteOf(compared, "SUP-0001");
        RfqResponse.Quote zenith = quoteOf(compared, "SUP-0005");
        assertThat(compared.submitted()).isEqualTo(2);
        assertThat(zenith.lowest()).isTrue();
        assertThat(apex.fastest()).isTrue();
        assertThat(zenith.totalAmount()).isEqualByComparingTo("8850.00");        // 10 × 750 + 18% GST

        RfqResponse awarded = rfqService.award(id("PRO-001"), rfq.id(), zenith.id());
        entityManager.flush();
        assertThat(awarded.status()).isEqualTo("AWARDED");
        assertThat(awarded.poNumber()).isNotBlank();
        assertThat(quoteOf(awarded, "SUP-0001").status()).isEqualTo("LOST");
        assertThat(quoteOf(awarded, "SUP-0005").status()).isEqualTo("AWARDED");

        PurchaseOrder po = purchaseOrderRepository.findById(awarded.poId()).orElseThrow();
        assertThat(po.getStatus()).isEqualTo(PoStatus.SENT);
        assertThat(po.getSupplier().getSupplierCode()).isEqualTo("SUP-0005");
        assertThat(po.getItems().get(0).getUnitPrice()).isEqualByComparingTo("750");
        assertThat(po.getExpectedDeliveryDate()).isEqualTo(LocalDate.now().plusDays(9));
        assertThat(requisitionRepository.findById(pr.getId()).orElseThrow().getStatus())
                .isEqualTo(RequisitionStatus.CONVERTED_TO_PO);
        assertThat(myQuote("SUPU-003").poId()).isEqualTo(po.getId());
    }

    @Test
    void quotesAreSealedBetweenSuppliers() {
        PurchaseRequisition pr = approvedRequisition();
        rfqService.create(id("PRO-001"), invite(pr, "SUP-0001", "SUP-0005"));
        entityManager.flush();
        Long itemId = pr.getItems().get(0).getId();
        rfqService.submit(id("SUPU-001"), myQuote("SUPU-001").quoteId(), quote(itemId, "800", 5));
        entityManager.flush();

        // Zenith sees the items but not Apex's price, and cannot touch Apex's quote
        assertThat(myQuote("SUPU-003").items().get(0).myPrice()).isNull();
        Long apexQuote = myQuote("SUPU-001").quoteId();
        assertThatThrownBy(() -> rfqService.submit(id("SUPU-003"), apexQuote, quote(itemId, "1", 1)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void rulesForCreatingQuotingAndAwarding() {
        PurchaseRequisition pr = approvedRequisition();
        assertThatThrownBy(() -> rfqService.create(id("PRO-001"), invite(pr, "SUP-0001", "SUP-0001")))
                .isInstanceOf(BadRequestException.class);                        // needs 2 different suppliers

        RfqResponse rfq = rfqService.create(id("PRO-001"), invite(pr, "SUP-0001", "SUP-0005"));
        entityManager.flush();
        assertThatThrownBy(() -> rfqService.create(id("PRO-001"), invite(pr, "SUP-0001", "SUP-0005")))
                .isInstanceOf(InvalidRequestStateException.class);               // one open RFQ per request

        Long quoteId = myQuote("SUPU-001").quoteId();
        assertThatThrownBy(() -> rfqService.submit(id("SUPU-001"), quoteId,
                new QuoteSubmit(5, null, List.of())))
                .isInstanceOf(BadRequestException.class);                        // every item needs a price

        Long notSubmitted = quoteOf(rfqService.get(id("PRO-001"), rfq.id()), "SUP-0005").id();
        assertThatThrownBy(() -> rfqService.award(id("PRO-001"), rfq.id(), notSubmitted))
                .isInstanceOf(InvalidRequestStateException.class);               // only submitted quotes
    }

    @Test
    void declineAndCancel() {
        PurchaseRequisition pr = approvedRequisition();
        RfqResponse rfq = rfqService.create(id("PRO-001"), invite(pr, "SUP-0001", "SUP-0005"));
        entityManager.flush();

        assertThat(rfqService.decline(id("SUPU-001"), myQuote("SUPU-001").quoteId(), "Out of stock").status())
                .isEqualTo("DECLINED");
        assertThat(rfqService.cancel(id("PRO-001"), rfq.id()).status()).isEqualTo("CANCELLED");
        entityManager.flush();

        Long zenithQuote = myQuote("SUPU-003").quoteId();
        Long itemId = pr.getItems().get(0).getId();
        assertThatThrownBy(() -> rfqService.submit(id("SUPU-003"), zenithQuote, quote(itemId, "700", 5)))
                .isInstanceOf(InvalidRequestStateException.class);
    }

    // ---------- helpers ----------

    private RfqResponse.Quote quoteOf(RfqResponse rfq, String supplierCode) {
        return rfq.quotes().stream().filter(q -> q.supplierCode().equals(supplierCode)).findFirst().orElseThrow();
    }

    private SupplierQuoteResponse myQuote(String supplierUser) {
        return rfqService.myQuotes(id(supplierUser)).get(0);                    // newest first
    }

    private QuoteSubmit quote(Long itemId, String price, int days) {
        return new QuoteSubmit(days, "Test quote", List.of(new QuoteSubmit.Line(itemId, new BigDecimal(price))));
    }

    private RfqCreate invite(PurchaseRequisition pr, String... supplierCodes) {
        List<Long> ids = List.of(supplierCodes).stream()
                .map(code -> supplierRepository.findAll().stream()
                        .filter(s -> s.getSupplierCode().equals(code)).findFirst().orElseThrow().getId())
                .toList();
        return new RfqCreate(pr.getId(), ids, LocalDate.now().plusDays(3), "Delivery to Bhubaneswar office");
    }

    /** An approved requisition for an item no catalog has: 10 office chairs. */
    private PurchaseRequisition approvedRequisition() {
        RequisitionItemRequest item = new RequisitionItemRequest();
        item.setItemName("Ergonomic office chair");
        item.setQuantity(BigDecimal.TEN);
        item.setEstimatedUnitPrice(new BigDecimal("800"));

        RequisitionRequest request = new RequisitionRequest();
        request.setTitle("Chairs for the new bay");
        request.setJustification("New joiners");
        request.setCategoryId(categoryRepository.findAll().get(0).getId());
        request.setItems(List.of(item));

        RequisitionResponse created = requisitionService.create(request, id("EMP-001"));
        PurchaseRequisition pr = requisitionRepository.findById(created.getId()).orElseThrow();
        pr.setStatus(RequisitionStatus.APPROVED);
        return requisitionRepository.saveAndFlush(pr);
    }

    private Long id(String employeeCode) {
        return userRepository.findByEmployeeCode(employeeCode).orElseThrow().getId();
    }
}
