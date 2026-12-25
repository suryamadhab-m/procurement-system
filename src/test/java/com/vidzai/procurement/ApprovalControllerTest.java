package com.vidzai.procurement;

import com.vidzai.procurement.entity.*;
import com.vidzai.procurement.repository.*;
import com.vidzai.procurement.service.ApprovalEngineService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Calls the real approval endpoints over HTTP (MockMvc) as different users. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ApprovalControllerTest {
    @Autowired TestTokens tokens;
    @Autowired MockMvc mvc;
    @Autowired ApprovalEngineService engine;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired PurchaseRequisitionRepository requisitionRepository;
    @Autowired ApprovalStepRepository stepRepository;

    @Test
    void fullChainManagerProcurementFinanceThroughTheApi() throws Exception {
        PurchaseRequisition pr = submitted("EMP-001", "250000");          // Rahul, Rs 2,50,000

        // Anita (manager) sees it in her queue and approves level 1
        mvc.perform(get("/api/approvals/pending").header("Authorization", tokens.bearer(id("MGR-001"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].prNumber", hasItem(pr.getPrNumber())));
        mvc.perform(post("/api/approvals/{stepId}/approve", pendingStepId(pr))
                        .header("Authorization", tokens.bearer(id("MGR-001")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comments\":\"Approved for the new team\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"))
                .andExpect(jsonPath("$.data.requisitionStatus").value("PENDING_PROCUREMENT"));

        // Vikram (procurement) approves level 2 - no body needed to approve
        mvc.perform(post("/api/approvals/{stepId}/approve", pendingStepId(pr)).header("Authorization", tokens.bearer(id("PRO-001"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.requisitionStatus").value("PENDING_FINANCE"));

        // Neha (finance) approves level 3 -> fully APPROVED
        mvc.perform(post("/api/approvals/{stepId}/approve", pendingStepId(pr)).header("Authorization", tokens.bearer(id("FIN-001"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.requisitionStatus").value("APPROVED"));

        // History shows all three levels approved, with who acted
        mvc.perform(get("/api/requisitions/{id}/approval-history", pr.getId())
                        .header("Authorization", tokens.bearer(id("EMP-001"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(3)))
                .andExpect(jsonPath("$.data[*].status", everyItem(is("APPROVED"))))
                .andExpect(jsonPath("$.data[0].actedByName").value("Anita Rao"));
    }

    @Test
    void queueShowsOnlyStepsTheUserCanActOn() throws Exception {
        PurchaseRequisition pr = submitted("EMP-001", "40000");           // L1 assigned to Anita

        mvc.perform(get("/api/approvals/pending").header("Authorization", tokens.bearer(id("MGR-002"))))   // Karan
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].prNumber", not(hasItem(pr.getPrNumber()))));
        mvc.perform(get("/api/approvals/pending").header("Authorization", tokens.bearer(id("EMP-001"))))   // Rahul himself
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].prNumber", not(hasItem(pr.getPrNumber()))));
    }

    @Test
    void rejectNeedsCommentsThenClosesTheRequisition() throws Exception {
        PurchaseRequisition pr = submitted("EMP-001", "120000");
        Long stepId = pendingStepId(pr);

        mvc.perform(post("/api/approvals/{stepId}/reject", stepId).header("Authorization", tokens.bearer(id("MGR-001"))))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/approvals/{stepId}/reject", stepId)
                        .header("Authorization", tokens.bearer(id("MGR-001")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comments\":\"Not in this quarter's plan\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.requisitionStatus").value("REJECTED"));

        mvc.perform(post("/api/approvals/{stepId}/approve", stepId).header("Authorization", tokens.bearer(id("MGR-001"))))
                .andExpect(status().isConflict());                          // already decided
    }

    @Test
    void returnSendsItBackToTheRequester() throws Exception {
        PurchaseRequisition pr = submitted("EMP-001", "40000");
        mvc.perform(post("/api/approvals/{stepId}/return", pendingStepId(pr))
                        .header("Authorization", tokens.bearer(id("MGR-001")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"comments\":\"Please add the laptop model\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RETURNED"))
                .andExpect(jsonPath("$.data.requisitionStatus").value("RETURNED"));
    }

    @Test
    void forbiddenAndMissingHeaderCases() throws Exception {
        PurchaseRequisition pr = submitted("EMP-001", "40000");
        Long stepId = pendingStepId(pr);

        mvc.perform(post("/api/approvals/{stepId}/approve", stepId).header("Authorization", tokens.bearer(id("EMP-001"))))
                .andExpect(status().isForbidden());                         // own requisition
        mvc.perform(post("/api/approvals/{stepId}/approve", stepId).header("Authorization", tokens.bearer(id("MGR-002"))))
                .andExpect(status().isForbidden());                         // not the assigned manager
        mvc.perform(get("/api/approvals/pending"))
                .andExpect(status().isUnauthorized());                      // no token
        mvc.perform(get("/api/requisitions/{id}/approval-history", 999999)
                        .header("Authorization", tokens.bearer(id("EMP-001"))))
                .andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------------- helpers

    private PurchaseRequisition submitted(String employeeCode, String amount) {
        User requester = userRepository.findByEmployeeCode(employeeCode).orElseThrow();
        Category itHardware = categoryRepository.findAll().stream()
                .filter(c -> c.getCode().equals("IT_HW")).findFirst().orElseThrow();

        PurchaseRequisition pr = new PurchaseRequisition();
        pr.setPrNumber("PR-API-" + System.nanoTime());
        pr.setTitle("Laptops for new joiners");
        pr.setRequester(requester);
        pr.setDepartment(requester.getDepartment());
        pr.setCategory(itHardware);

        RequisitionItem item = new RequisitionItem();
        item.setItemName("Laptop");
        item.setQuantity(BigDecimal.ONE);
        item.setEstimatedUnitPrice(new BigDecimal(amount));
        item.calculateLineTotal();
        pr.addItem(item);
        pr.recalculateTotal();
        requisitionRepository.saveAndFlush(pr);

        engine.startApproval(pr);
        return pr;
    }

    private Long pendingStepId(PurchaseRequisition pr) {
        return stepRepository.findByRequisition_IdOrderByApprovalLevelAsc(pr.getId()).stream()
                .filter(s -> s.getStatus() == StepStatus.PENDING)
                .findFirst().orElseThrow().getId();
    }

    private Long id(String employeeCode) {
        return userRepository.findByEmployeeCode(employeeCode).orElseThrow().getId();
    }
}