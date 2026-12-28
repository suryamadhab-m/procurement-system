package com.vidzai.procurement.controller;

import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.security.JwtService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.vidzai.procurement.dto.*;
import com.vidzai.procurement.entity.*;
import com.vidzai.procurement.repository.*;
import com.vidzai.procurement.service.*;
import jakarta.persistence.EntityManager;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JwtService jwtService;

    @Autowired
    UserRepository userRepository;

    @Autowired
    RequisitionService requisitionService;

    @Autowired
    PurchaseOrderService purchaseOrderService;

    @Autowired
    PurchaseRequisitionRepository requisitionRepository;

    @Autowired
    SupplierRepository supplierRepository;

    @Autowired
    CategoryRepository categoryRepository;

    @Autowired
    EntityManager entityManager;

    private String token(String employeeCode) {
        User user = userRepository.findByEmployeeCode(employeeCode)
                .orElseThrow();

        return jwtService.generate(user.getId());
    }

    @Test
    void requestWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/requisitions"))
                .andExpect(status().isUnauthorized());
    }
    @Test
    void tamperedTokenReturns401() throws Exception {
        String validToken = token("EMP-001");
        String tamperedToken = validToken + "invalid";

        mockMvc.perform(get("/api/requisitions")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + tamperedToken))
                .andExpect(status().isUnauthorized());
    }
    @Test
    void employeeCannotAccessAuditLogs() throws Exception {
        String rahulToken = token("EMP-001");

        mockMvc.perform(get("/api/audit-logs")
                        .param("entityType", "REQUISITION")
                        .param("entityId", "1")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + rahulToken))
                .andExpect(status().isForbidden());
    }
    @Test
    void supplierCannotAccessRequisitions() throws Exception {
        String supplierToken = token("SUPU-001");

        mockMvc.perform(get("/api/requisitions")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + supplierToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void supplierCannotAccessAnotherSuppliersPurchaseOrder() throws Exception {

        // Create approved laptop requisition
        PurchaseRequisition requisition = approvedLaptopRequisition(2);

        // Get Zenith supplier
        Supplier zenith = supplier("SUP-0005");

        // Create automatic PO for Zenith
        PurchaseOrderResponse po = purchaseOrderService.createAutomatic(
                requisition,
                laptopPlan(requisition, zenith, "48500"),
                id("FIN-001")
        );

        entityManager.flush();

        Long poId = po.getId();


        String apexToken = token("SUPU-001");

        mockMvc.perform(get("/api/supplier/orders/" + poId)
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + apexToken))
                .andExpect(status().isNotFound());


        String zenithToken = token("SUPU-003");

        mockMvc.perform(get("/api/supplier/orders/" + poId)
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + zenithToken))
                .andExpect(status().isOk());
    }
    private AutoPoPlan laptopPlan(
            PurchaseRequisition requisition,
            Supplier supplier,
            String unitPrice) {

        Long itemId = requisition.getItems().get(0).getId();

        return new AutoPoPlan(
                supplier,
                Map.of(itemId, new BigDecimal(unitPrice)),
                5,
                new BigDecimal("86.31"),
                "Test plan"
        );
    }

    private PurchaseRequisition approvedLaptopRequisition(int quantity) {

        RequisitionItemRequest item = new RequisitionItemRequest();
        item.setItemName("Laptop");
        item.setQuantity(BigDecimal.valueOf(quantity));
        item.setEstimatedUnitPrice(new BigDecimal("50000"));

        RequisitionRequest request = new RequisitionRequest();
        request.setTitle("Laptops for the security test");
        request.setJustification("Required for the project team");

        request.setCategoryId(categoryRepository.findAll().stream()
                .filter(category -> category.getCode().equals("IT_HW"))
                .findFirst()
                .orElseThrow()
                .getId());

        request.setItems(List.of(item));

        RequisitionResponse created =
                requisitionService.create(request, id("EMP-001"));

        PurchaseRequisition requisition =
                requisitionRepository.findById(created.getId())
                        .orElseThrow();

        requisition.setStatus(RequisitionStatus.APPROVED);

        return requisitionRepository.saveAndFlush(requisition);
    }

    private Supplier supplier(String code) {
        return supplierRepository.findAll().stream()
                .filter(s -> s.getSupplierCode().equals(code))
                .findFirst()
                .orElseThrow();
    }

    private Long id(String employeeCode) {
        return userRepository.findByEmployeeCode(employeeCode)
                .orElseThrow()
                .getId();
    }
}
