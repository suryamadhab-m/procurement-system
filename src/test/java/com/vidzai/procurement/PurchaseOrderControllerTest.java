package com.vidzai.procurement;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vidzai.procurement.dto.RequisitionItemRequest;
import com.vidzai.procurement.dto.RequisitionRequest;
import com.vidzai.procurement.dto.RequisitionResponse;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.service.RequisitionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PurchaseOrderControllerTest {
    @Autowired TestTokens tokens;
    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired RequisitionService requisitionService;
    @Autowired PurchaseRequisitionRepository requisitionRepository;
    @Autowired SupplierRepository supplierRepository;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;

    @Test
    void createsPurchaseOrderThroughHttpApi() throws Exception {
        PurchaseRequisition requisition = approvedRequisition();
        Map<String, Object> body = Map.of(
                "requisitionId", requisition.getId(),
                "supplierId", activeSupplierId(),
                "expectedDeliveryDate", LocalDate.now().plusDays(14).toString(),
                "paymentTerms", "Net 30",
                "items", new Object[]{Map.of(
                        "requisitionItemId", requisition.getItems().get(0).getId(),
                        "quantity", 5,
                        "unitPrice", 48500,
                        "taxPercent", 18
                )});

        mockMvc.perform(post("/api/purchase-orders")
                        .header("Authorization", tokens.bearer(id("PRO-001")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.poNumber", startsWith("PO-")))
                .andExpect(jsonPath("$.data.status").value("CREATED"))
                .andExpect(jsonPath("$.data.grandTotal").value(286150));
    }

    @Test
    void rejectsPurchaseOrderWithoutItems() throws Exception {
        PurchaseRequisition requisition = approvedRequisition();
        Map<String, Object> body = Map.of(
                "requisitionId", requisition.getId(),
                "supplierId", activeSupplierId(),
                "expectedDeliveryDate", LocalDate.now().plusDays(14).toString(),
                "items", new Object[]{});

        mockMvc.perform(post("/api/purchase-orders")
                        .header("Authorization", tokens.bearer(id("PRO-001")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    // ---------- helpers ----------

    private PurchaseRequisition approvedRequisition() {
        RequisitionItemRequest item = new RequisitionItemRequest();
        item.setItemName("Laptop");
        item.setQuantity(BigDecimal.valueOf(5));
        item.setEstimatedUnitPrice(new BigDecimal("50000"));

        RequisitionRequest request = new RequisitionRequest();
        request.setTitle("Laptops for the project team");
        request.setJustification("Required for the project team");
        request.setCategoryId(categoryRepository.findAll().stream()
                .filter(category -> category.getCode().equals("IT_HW"))
                .findFirst().orElseThrow().getId());
        request.setItems(List.of(item));

        RequisitionResponse created = requisitionService.create(request, id("EMP-001"));
        PurchaseRequisition requisition = requisitionRepository.findById(created.getId()).orElseThrow();
        requisition.setStatus(RequisitionStatus.APPROVED);
        return requisitionRepository.saveAndFlush(requisition);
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