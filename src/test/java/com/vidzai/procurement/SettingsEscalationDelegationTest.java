package com.vidzai.procurement;

import com.vidzai.procurement.dto.ApprovalRuleSetting;
import com.vidzai.procurement.dto.ApprovalRuleUpdateRequest;
import com.vidzai.procurement.dto.DelegationCreate;
import com.vidzai.procurement.dto.DelegationResponse;
import com.vidzai.procurement.dto.PendingApprovalResponse;
import com.vidzai.procurement.dto.RequisitionItemRequest;
import com.vidzai.procurement.dto.RequisitionRequest;
import com.vidzai.procurement.dto.RequisitionResponse;
import com.vidzai.procurement.dto.SettingsResponse;
import com.vidzai.procurement.dto.SettingsUpdateRequest;
import com.vidzai.procurement.entity.ApprovalStep;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.repository.ApprovalStepRepository;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.service.ApprovalService;
import com.vidzai.procurement.service.DelegationService;
import com.vidzai.procurement.service.EscalationService;
import com.vidzai.procurement.service.RequisitionService;
import com.vidzai.procurement.service.SettingsService;
import com.vidzai.procurement.service.SupplierSelectionService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Admin settings (weights, approval levels), approval escalation and approval delegation. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SettingsEscalationDelegationTest {

    @Autowired SettingsService settingsService;
    @Autowired EscalationService escalationService;
    @Autowired DelegationService delegationService;
    @Autowired ApprovalService approvalService;
    @Autowired RequisitionService requisitionService;
    @Autowired SupplierSelectionService selectionService;
    @Autowired PurchaseRequisitionRepository requisitionRepository;
    @Autowired ApprovalStepRepository stepRepository;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired EntityManager entityManager;

    // ---------- Admin settings ----------

    @Test
    void weightsMustAddUpTo100AndOnlyAdminCanChangeThem() {
        assertThatThrownBy(() -> settingsService.update(id("ADM-001"), new SettingsUpdateRequest(50, 30, 20, 10, true, null)))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> settingsService.get(id("PRO-001")))
                .isInstanceOf(ForbiddenActionException.class);

        SettingsResponse saved = settingsService.update(id("ADM-001"), new SettingsUpdateRequest(50, 25, 15, 10, false, null));
        assertThat(saved.weights().price()).isEqualTo(50);
        assertThat(saved.escalationEnabled()).isFalse();
    }

    @Test
    void changingTheWeightsChangesTheChosenSupplier() {
        PurchaseRequisition laptops = requisition(1);
        // Default 40/30/20/10: Apex wins (better rating and faster delivery)
        assertThat(selectionService.select(laptops).orElseThrow().winner().supplier().getSupplierCode()).isEqualTo("SUP-0001");

        // Price only: the cheaper Zenith (₹48,500) wins with a full price score
        settingsService.update(id("ADM-001"), new SettingsUpdateRequest(100, 0, 0, 0, true, null));
        var result = selectionService.select(laptops).orElseThrow();
        assertThat(result.winner().supplier().getSupplierCode()).isEqualTo("SUP-0005");
        assertThat(result.winner().score()).isEqualTo(100.0);
    }

    @Test
    void raisingTheFinanceLimitSkipsFinanceForSmallerRequests() {
        ApprovalRuleSetting finance = settingsService.get(id("ADM-001")).approvalRules().stream()
                .filter(rule -> rule.level() == 3).findFirst().orElseThrow();
        settingsService.updateRule(id("ADM-001"), finance.id(),
                new ApprovalRuleUpdateRequest(new BigDecimal("200000"), 72, true));

        PurchaseRequisition request = submitted(3);                       // 3 × 50,000 = 1.5 lakh
        approveNext(request, "MGR-001");
        approveNext(request, "PRO-001");
        assertThat(requisitionRepository.findById(request.getId()).orElseThrow().getStatus())
                .isEqualTo(RequisitionStatus.APPROVED);                   // no Finance step any more
    }

    @Test
    void levelsOneAndTwoCannotBeSwitchedOff() {
        ApprovalRuleSetting manager = settingsService.get(id("ADM-001")).approvalRules().stream()
                .filter(rule -> rule.level() == 1).findFirst().orElseThrow();
        assertThatThrownBy(() -> settingsService.updateRule(id("ADM-001"), manager.id(),
                new ApprovalRuleUpdateRequest(BigDecimal.ZERO, 48, false)))
                .isInstanceOf(BadRequestException.class);
    }

    // ---------- Escalation ----------

    @Test
    void overdueApprovalIsEscalatedToAdminWhoCanApproveIt() {
        PurchaseRequisition request = submitted(1);
        ApprovalStep step = pendingStep(request);
        step.setDueAt(LocalDateTime.now().minusHours(1));                 // deadline passed
        stepRepository.saveAndFlush(step);

        assertThat(escalationService.escalateOverdue(null)).isEqualTo(1);
        assertThat(escalationService.escalateOverdue(null)).isZero();     // not escalated twice

        PendingApprovalResponse forAdmin = approvalService.pendingFor(id("ADM-001")).stream()
                .filter(p -> p.getRequisitionId().equals(request.getId())).findFirst().orElseThrow();
        assertThat(forAdmin.isEscalatedToMe()).isTrue();

        var approved = approvalService.approve(forAdmin.getStepId(), id("ADM-001"), "Approving as it was overdue");
        assertThat(approved.getComments()).contains("escalated to");
    }

    // ---------- Delegation ----------

    @Test
    void managerOnLeaveHandsApprovalsToAColleague() {
        Long anita = id("MGR-001");
        Long karan = id("MGR-002");
        PurchaseRequisition request = submitted(1);                       // waits for Anita (IT manager)

        assertThat(approvalService.pendingFor(karan)).extracting(PendingApprovalResponse::getRequisitionId)
                .doesNotContain(request.getId());

        DelegationResponse delegation = delegationService.create(anita,
                new DelegationCreate(karan, LocalDate.now(), LocalDate.now().plusDays(3), "On leave"));
        assertThat(delegation.inEffect()).isTrue();

        PendingApprovalResponse forKaran = approvalService.pendingFor(karan).stream()
                .filter(p -> p.getRequisitionId().equals(request.getId())).findFirst().orElseThrow();
        assertThat(forKaran.getOnBehalfOf()).isEqualTo("Anita Rao");

        var approved = approvalService.approve(forKaran.getStepId(), karan, null);
        assertThat(approved.getComments()).contains("on behalf of Anita Rao");
    }

    @Test
    void delegationNeedsAColleagueWithTheSameRoleAndCanBeCancelled() {
        Long anita = id("MGR-001");
        assertThatThrownBy(() -> delegationService.create(anita,
                new DelegationCreate(id("EMP-001"), LocalDate.now(), LocalDate.now().plusDays(1), null)))
                .isInstanceOf(BadRequestException.class);

        DelegationResponse delegation = delegationService.create(anita,
                new DelegationCreate(id("MGR-002"), LocalDate.now(), LocalDate.now().plusDays(1), null));
        assertThat(delegationService.cancel(anita, delegation.id()).active()).isFalse();
        assertThat(delegationService.activeDelegatorsFor(id("MGR-002"))).isEmpty();
    }

    // ---------- helpers ----------

    private void approveNext(PurchaseRequisition request, String approverCode) {
        Long approver = id(approverCode);
        PendingApprovalResponse step = approvalService.pendingFor(approver).stream()
                .filter(p -> p.getRequisitionId().equals(request.getId())).findFirst().orElseThrow();
        approvalService.approve(step.getStepId(), approver, null);
        entityManager.flush();
    }

    private ApprovalStep pendingStep(PurchaseRequisition request) {
        return stepRepository.findByRequisition_IdOrderByApprovalLevelAsc(request.getId()).stream()
                .filter(s -> s.getStatus() == com.vidzai.procurement.entity.StepStatus.PENDING)
                .findFirst().orElseThrow();
    }

    private PurchaseRequisition submitted(int laptops) {
        RequisitionResponse created = requisitionService.create(laptopRequest(laptops), id("EMP-001"));
        requisitionService.submit(created.getId(), id("EMP-001"));
        entityManager.flush();
        return requisitionRepository.findById(created.getId()).orElseThrow();
    }

    private PurchaseRequisition requisition(int laptops) {
        RequisitionResponse created = requisitionService.create(laptopRequest(laptops), id("EMP-001"));
        entityManager.flush();
        return requisitionRepository.findById(created.getId()).orElseThrow();
    }

    private RequisitionRequest laptopRequest(int quantity) {
        RequisitionItemRequest item = new RequisitionItemRequest();
        item.setItemName("Laptop");
        item.setQuantity(BigDecimal.valueOf(quantity));
        item.setEstimatedUnitPrice(new BigDecimal("50000"));

        RequisitionRequest request = new RequisitionRequest();
        request.setTitle("Laptops for new hires");
        request.setJustification("Two developers are joining");
        request.setCategoryId(categoryRepository.findAll().stream()
                .filter(category -> category.getCode().equals("IT_HW"))
                .findFirst().orElseThrow().getId());
        request.setItems(List.of(item));
        return request;
    }

    private Long id(String employeeCode) {
        return userRepository.findByEmployeeCode(employeeCode).orElseThrow().getId();
    }
}
