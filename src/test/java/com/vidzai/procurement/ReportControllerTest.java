package com.vidzai.procurement;

import com.vidzai.procurement.dto.CreatePurchaseOrderRequest;
import com.vidzai.procurement.dto.PoItemRequest;
import com.vidzai.procurement.dto.RequisitionItemRequest;
import com.vidzai.procurement.dto.RequisitionRequest;
import com.vidzai.procurement.dto.RequisitionResponse;
import com.vidzai.procurement.entity.PurchaseOrder;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.entity.SupplierPerformance;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import com.vidzai.procurement.repository.SupplierPerformanceRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.service.PurchaseOrderService;
import com.vidzai.procurement.service.RequisitionService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ReportControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired RequisitionService requisitionService;
    @Autowired PurchaseOrderService purchaseOrderService;
    @Autowired PurchaseRequisitionRepository requisitionRepository;
    @Autowired PurchaseOrderRepository purchaseOrderRepository;
    @Autowired SupplierPerformanceRepository supplierPerformanceRepository;
    @Autowired SupplierRepository supplierRepository;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;

    @Test
    void spendReportGroupsPurchaseOrdersAndReturnsBudgetMetrics() throws Exception {
        createPurchaseOrder("EMP-001", "IT_HW", "48500");

        mockMvc.perform(get("/api/reports/spend")
                        .header("X-User-Id", id("PRO-001"))
                        .param("groupBy", "department")
                        .param("from", LocalDate.now().minusDays(1).toString())
                        .param("to", LocalDate.now().plusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.groupBy").value("department"))
                .andExpect(jsonPath("$.data.currency").value("INR"))
                .andExpect(jsonPath("$.data.rows[0].key").value("IT"))
                .andExpect(jsonPath("$.data.rows[0].poCount").value(1))
                .andExpect(jsonPath("$.data.rows[0].totalSpend").value(286150))
                .andExpect(jsonPath("$.data.rows[0].budgetAllocated").value(5000000))
                .andExpect(jsonPath("$.data.rows[0].budgetUsedPercent").value(5.72));
    }

    @Test
    void managerSpendAndBudgetReportsAreLimitedToTheirDepartment() throws Exception {
        createPurchaseOrder("EMP-001", "IT_HW", "48500");
        createPurchaseOrder("EMP-002", "OFFICE", "1000");

        mockMvc.perform(get("/api/reports/spend")
                        .header("X-User-Id", id("MGR-001"))
                        .param("groupBy", "department")
                        .param("from", LocalDate.now().minusDays(1).toString())
                        .param("to", LocalDate.now().plusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rows.length()").value(1))
                .andExpect(jsonPath("$.data.rows[0].key").value("IT"));

        mockMvc.perform(get("/api/reports/budget-utilization")
                        .header("X-User-Id", id("MGR-001")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rows.length()").value(1))
                .andExpect(jsonPath("$.data.rows[0].departmentCode").value("IT"));
    }

    @Test
    void rejectsInvalidSpendGroupAndDateRange() throws Exception {
        String from = LocalDate.now().toString();
        String to = LocalDate.now().minusDays(1).toString();

        mockMvc.perform(get("/api/reports/spend")
                        .header("X-User-Id", id("PRO-001"))
                        .param("groupBy", "user")
                        .param("from", from)
                        .param("to", to))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/reports/spend")
                        .header("X-User-Id", id("PRO-001"))
                        .param("groupBy", "supplier")
                        .param("from", from)
                        .param("to", to))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("from date must be on or before to date"));

        mockMvc.perform(get("/api/reports/spend")
                        .header("X-User-Id", id("PRO-001"))
                        .param("groupBy", "supplier")
                        .param("from", "not-a-date")
                        .param("to", LocalDate.now().toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Invalid value 'not-a-date' for 'from'. It must be a date in yyyy-MM-dd format."));
    }

    @Test
    void groupsSpendByCategoryAndSupplierCodes() throws Exception {
        createPurchaseOrder("EMP-001", "IT_HW", "48500");

        for (String groupBy : List.of("category", "supplier")) {
            String expectedKey = groupBy.equals("category") ? "IT_HW" : "SUP-0001";
            mockMvc.perform(get("/api/reports/spend")
                            .header("X-User-Id", id("PRO-001"))
                            .param("groupBy", groupBy)
                            .param("from", LocalDate.now().minusDays(1).toString())
                            .param("to", LocalDate.now().plusDays(1).toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.rows[0].key").value(expectedKey))
                    .andExpect(jsonPath("$.data.rows[0].budgetAllocated").doesNotExist());
        }
    }

    @Test
    void supplierPerformanceReportAggregatesEvaluationsAndEnforcesItsRole() throws Exception {
        PurchaseOrder purchaseOrder = createPurchaseOrder("EMP-001", "IT_HW", "48500");
        SupplierPerformance evaluation = new SupplierPerformance();
        evaluation.setSupplier(purchaseOrder.getSupplier());
        evaluation.setPurchaseOrder(purchaseOrder);
        evaluation.setOnTimeScore(5);
        evaluation.setQualityScore(4);
        evaluation.setPriceScore(3);
        evaluation.setOverallScore(new BigDecimal("4.00"));
        evaluation.setEvaluatedBy(userRepository.findByEmployeeCode("PRO-001").orElseThrow());
        supplierPerformanceRepository.saveAndFlush(evaluation);

        mockMvc.perform(get("/api/reports/supplier-performance")
                        .header("X-User-Id", id("PRO-001")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rows[0].supplierCode").value("SUP-0001"))
                .andExpect(jsonPath("$.data.rows[0].evaluationCount").value(1))
                .andExpect(jsonPath("$.data.rows[0].averageOverallScore").value(4.0));

        mockMvc.perform(get("/api/reports/supplier-performance")
                        .header("X-User-Id", id("MGR-001")))
                .andExpect(status().isForbidden());
    }

    @Test
    void exportsReportsAsValidPdfAndXlsxAttachments() throws Exception {
        MvcResult pdfResult = mockMvc.perform(get("/api/reports/budget-utilization/export")
                        .header("X-User-Id", id("FIN-001"))
                        .param("format", "pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition", startsWith("attachment; filename=")))
                .andExpect(result -> assertThat(result.getResponse().getContentAsByteArray())
                        .startsWith("%PDF-".getBytes(java.nio.charset.StandardCharsets.US_ASCII)))
                .andReturn();
        try (PDDocument pdf = PDDocument.load(pdfResult.getResponse().getContentAsByteArray())) {
            assertThat(pdf.getNumberOfPages()).isPositive();
            assertThat(new PDFTextStripper().getText(pdf)).contains("Budget utilization report");
        }

        MvcResult xlsxResult = mockMvc.perform(get("/api/reports/budget-utilization/export")
                        .header("X-User-Id", id("FIN-001"))
                        .param("format", "xlsx"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andExpect(result -> assertThat(result.getResponse().getContentAsByteArray())
                        .startsWith("PK".getBytes(java.nio.charset.StandardCharsets.US_ASCII)))
                .andReturn();
        try (var workbook = WorkbookFactory.create(new ByteArrayInputStream(
                xlsxResult.getResponse().getContentAsByteArray()))) {
            assertThat(workbook.getSheetAt(0).getRow(2).getCell(0).getStringCellValue())
                    .isEqualTo("Department code");
        }
    }

    private PurchaseOrder createPurchaseOrder(String requesterCode, String categoryCode, String unitPrice) {
        RequisitionItemRequest item = new RequisitionItemRequest();
        item.setItemName("Report test item");
        item.setQuantity(BigDecimal.valueOf(5));
        item.setEstimatedUnitPrice(new BigDecimal("50000"));

        RequisitionRequest request = new RequisitionRequest();
        request.setTitle("Report test requisition");
        request.setJustification("Created for report integration tests");
        request.setCategoryId(categoryRepository.findAll().stream()
                .filter(category -> category.getCode().equals(categoryCode))
                .findFirst().orElseThrow().getId());
        request.setItems(List.of(item));

        RequisitionResponse created = requisitionService.create(request, id(requesterCode));
        PurchaseRequisition requisition = requisitionRepository.findById(created.getId()).orElseThrow();
        requisition.setStatus(RequisitionStatus.APPROVED);
        requisitionRepository.saveAndFlush(requisition);

        PoItemRequest poItem = new PoItemRequest();
        poItem.setRequisitionItemId(requisition.getItems().get(0).getId());
        poItem.setQuantity(BigDecimal.valueOf(5));
        poItem.setUnitPrice(new BigDecimal(unitPrice));

        CreatePurchaseOrderRequest poRequest = new CreatePurchaseOrderRequest();
        poRequest.setRequisitionId(requisition.getId());
        poRequest.setSupplierId(supplierRepository.findAll().stream()
                .filter(supplier -> supplier.getSupplierCode().equals("SUP-0001"))
                .findFirst().orElseThrow().getId());
        poRequest.setItems(List.of(poItem));
        Long creatorId = id("PRO-001");
        Long purchaseOrderId = purchaseOrderService.create(poRequest, creatorId).getId();
        return purchaseOrderRepository.findById(purchaseOrderId).orElseThrow();
    }

    private Long id(String employeeCode) {
        return userRepository.findByEmployeeCode(employeeCode).orElseThrow().getId();
    }

}
