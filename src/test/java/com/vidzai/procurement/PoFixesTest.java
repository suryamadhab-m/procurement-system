package com.vidzai.procurement;

import com.vidzai.procurement.dto.AutoPoPlan;
import com.vidzai.procurement.dto.PurchaseOrderResponse;
import com.vidzai.procurement.dto.RequisitionItemRequest;
import com.vidzai.procurement.dto.RequisitionRequest;
import com.vidzai.procurement.dto.RequisitionResponse;
import com.vidzai.procurement.entity.PurchaseOrder;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.SupplierProduct;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import com.vidzai.procurement.repository.SupplierProductRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.UserRepository;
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

/** Automatic POs get a delivery address, and cancelling one gives the reserved stock back. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PoFixesTest {

    @Autowired RequisitionService requisitionService;
    @Autowired PurchaseOrderService purchaseOrderService;
    @Autowired PurchaseOrderLifecycleService lifecycleService;
    @Autowired PurchaseRequisitionRepository requisitionRepository;
    @Autowired PurchaseOrderRepository purchaseOrderRepository;
    @Autowired SupplierRepository supplierRepository;
    @Autowired SupplierProductRepository productRepository;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired EntityManager entityManager;

    @Test
    void automaticPoHasTheDepartmentAsDeliveryAddress() {
        PurchaseOrderResponse po = autoPoForApex(1);
        PurchaseOrder saved = purchaseOrderRepository.findById(po.getId()).orElseThrow();
        assertThat(saved.getDeliveryAddress()).isNotBlank().endsWith("department, Head office");
    }

    @Test
    void cancellingAnAutomaticPoGivesTheStockBack() {
        Supplier apex = apex();
        BigDecimal before = laptop(apex).getAvailableQty();

        PurchaseOrderResponse po = autoPoForApex(2);
        assertThat(laptop(apex).getAvailableQty()).isEqualByComparingTo(before.subtract(new BigDecimal("2")));

        lifecycleService.cancelPo(po.getId(), id("PRO-001"), "Budget moved to next quarter");
        entityManager.flush();
        assertThat(laptop(apex).getAvailableQty()).isEqualByComparingTo(before);
    }

    // ---------- helpers ----------

    private SupplierProduct laptop(Supplier supplier) {
        return productRepository.findBySupplier_IdAndItemNameIgnoreCaseAndActiveTrue(supplier.getId(), "Laptop")
                .orElseThrow();
    }

    private Supplier apex() {
        return supplierRepository.findAll().stream()
                .filter(s -> s.getSupplierCode().equals("SUP-0001")).findFirst().orElseThrow();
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
        AutoPoPlan plan = new AutoPoPlan(apex(), Map.of(itemId, new BigDecimal("52000")), 5,
                new BigDecimal("86.31"), "Test plan");
        PurchaseOrderResponse po = purchaseOrderService.createAutomatic(requisition, plan, id("FIN-001"));
        entityManager.flush();
        return po;
    }

    private Long id(String employeeCode) {
        return userRepository.findByEmployeeCode(employeeCode).orElseThrow().getId();
    }
}
