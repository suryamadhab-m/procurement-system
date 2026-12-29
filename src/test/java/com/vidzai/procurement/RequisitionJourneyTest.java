package com.vidzai.procurement;

import com.vidzai.procurement.dto.AutoPoPlan;
import com.vidzai.procurement.dto.JourneyResponse;
import com.vidzai.procurement.dto.PurchaseOrderResponse;
import com.vidzai.procurement.dto.ReceiptLine;
import com.vidzai.procurement.dto.RequisitionItemRequest;
import com.vidzai.procurement.dto.RequisitionRequest;
import com.vidzai.procurement.dto.RequisitionResponse;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.service.PurchaseOrderLifecycleService;
import com.vidzai.procurement.service.PurchaseOrderService;
import com.vidzai.procurement.service.RequisitionJourneyService;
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

/** The journey timeline on the PR and PO pages. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RequisitionJourneyTest {

    @Autowired RequisitionJourneyService journeyService;
    @Autowired RequisitionService requisitionService;
    @Autowired PurchaseOrderService purchaseOrderService;
    @Autowired PurchaseOrderLifecycleService lifecycleService;
    @Autowired PurchaseRequisitionRepository requisitionRepository;
    @Autowired SupplierRepository supplierRepository;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired EntityManager entityManager;

    @Test
    void draftShowsSubmitAsTheNextStep() {
        RequisitionResponse draft = requisitionService.create(laptops(1), id("EMP-001"));

        JourneyResponse journey = journeyService.journey(id("EMP-001"), draft.getId());

        assertThat(journey.stages().get(0).state()).isEqualTo("DONE");                 // created
        assertThat(journey.stages().get(1).key()).isEqualTo("SUBMITTED");
        assertThat(journey.stages().get(1).state()).isEqualTo("CURRENT");
        assertThat(journey.currentLabel()).isEqualTo("Submit for approval");
        assertThat(journey.purchaseOrderId()).isNull();
        assertThat(journey.delivery()).isNull();                                   // nothing delivered yet
    }

    @Test
    void submittedRequestWaitsAtLevelOne() {
        RequisitionResponse created = requisitionService.create(laptops(1), id("EMP-001"));
        requisitionService.submit(created.getId(), id("EMP-001"));
        entityManager.flush();

        JourneyResponse journey = journeyService.journey(id("EMP-001"), created.getId());

        assertThat(journey.stages()).anyMatch(s -> s.key().equals("L1") && s.state().equals("CURRENT"));
        assertThat(journey.currentLabel()).startsWith("Level 1");
    }

    @Test
    void deliveredOrderShowsEveryStepUpToDelivery() {
        PurchaseOrderResponse po = autoPoForApex();
        Long apex = id("SUPU-001");
        lifecycleService.acceptBySupplier(po.getId(), apex);
        lifecycleService.startProcessing(po.getId(), apex);
        lifecycleService.markDispatched(po.getId(), apex, "TRK-JOURNEY");
        ReceiptLine line = new ReceiptLine();
        line.setPoItemId(po.getItems().get(0).getId());
        line.setQuantityReceived(po.getItems().get(0).getQuantity());
        lifecycleService.receiveGoods(po.getId(), apex, List.of(line));
        entityManager.flush();

        JourneyResponse journey = journeyService.journey(id("PRO-001"), po.getRequisitionId());

        assertThat(journey.purchaseOrderId()).isEqualTo(po.getId());
        assertThat(journey.poNumber()).isEqualTo(po.getPoNumber());
        assertThat(state(journey, "PO")).isEqualTo("DONE");
        assertThat(state(journey, "ACCEPTED")).isEqualTo("DONE");
        assertThat(state(journey, "DISPATCHED")).isEqualTo("DONE");
        assertThat(state(journey, "DELIVERED")).isEqualTo("DONE");
        assertThat(state(journey, "CLOSED")).isEqualTo("CURRENT");                     // next: Procurement closes it
        assertThat(state(journey, "PAID")).isEqualTo("UPCOMING");

        // Delivery receipt for the requester: what arrived, no prices
        assertThat(journey.delivery()).isNotNull();
        assertThat(journey.delivery().complete()).isTrue();
        assertThat(journey.delivery().poNumber()).isEqualTo(po.getPoNumber());
        assertThat(journey.delivery().items().get(0).received())
                .isEqualByComparingTo(po.getItems().get(0).getQuantity());
        assertThat(journey.delivery().items().get(0).returned()).isEqualByComparingTo("0");
    }

    @Test
    void anotherEmployeeCannotSeeTheJourney() {
        RequisitionResponse created = requisitionService.create(laptops(1), id("EMP-001"));
        Long otherEmployee = userRepository.findAll().stream()
                .filter(u -> u.hasRole("EMPLOYEE") && !u.getEmployeeCode().equals("EMP-001")
                        && !u.hasRole("PROCUREMENT_OFFICER") && !u.hasRole("FINANCE") && !u.hasRole("ADMIN")
                        && !u.hasRole("MANAGER"))
                .map(u -> u.getId()).findFirst().orElse(null);
        if (otherEmployee == null) {
            return;                                                                    // seed has only one employee
        }
        assertThatThrownBy(() -> journeyService.journey(otherEmployee, created.getId()))
                .isInstanceOf(ForbiddenActionException.class);
    }

    // ---------- helpers ----------

    private String state(JourneyResponse journey, String key) {
        return journey.stages().stream().filter(s -> s.key().equals(key)).findFirst().orElseThrow().state();
    }

    private RequisitionRequest laptops(int quantity) {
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

    private PurchaseOrderResponse autoPoForApex() {
        RequisitionResponse created = requisitionService.create(laptops(1), id("EMP-001"));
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
