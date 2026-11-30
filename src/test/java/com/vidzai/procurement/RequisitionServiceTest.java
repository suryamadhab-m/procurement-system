package com.vidzai.procurement;

import com.vidzai.procurement.dto.RequisitionItemRequest;
import com.vidzai.procurement.dto.RequisitionRequest;
import com.vidzai.procurement.dto.RequisitionResponse;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.entity.StepStatus;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.repository.ApprovalStepRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.UserRepository;
import com.vidzai.procurement.service.RequisitionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RequisitionServiceTest {

    @Autowired RequisitionService requisitionService;
    @Autowired PurchaseRequisitionRepository requisitionRepository;
    @Autowired ApprovalStepRepository approvalStepRepository;
    @Autowired SupplierRepository supplierRepository;
    @Autowired UserRepository userRepository;
    @Autowired CategoryRepository categoryRepository;

    @Test
    void createsRequisitionWithCalculatedItemAndTotalAmounts() {
        RequisitionResponse response = requisitionService.create(request("50000", 5), id("EMP-001"));

        assertThat(response.getStatus()).isEqualTo("DRAFT");
        assertThat(response.getPrNumber()).startsWith("PR-");
        assertThat(response.getTotalAmount()).isEqualByComparingTo("250000");
        assertThat(response.getRequesterName()).isEqualTo("Rahul Sharma");
        assertThat(response.getItems()).hasSize(1);
        assertThat(response.getItems().get(0).getLineTotal()).isEqualByComparingTo("250000");
    }

    @Test
    void submitsToApprovalEngineAndMakesSubmittedRequisitionUneditable() {
        Long requesterId = id("EMP-001");
        RequisitionResponse created = requisitionService.create(request("50000", 5), requesterId);

        RequisitionResponse submitted = requisitionService.submit(created.getId(), requesterId);

        assertThat(submitted.getStatus()).isEqualTo("PENDING_MANAGER");
        assertThat(submitted.getCurrentApprovalLevel()).isEqualTo(1);
        assertThat(approvalStepRepository.findByRequisition_IdOrderByApprovalLevelAsc(created.getId()))
                .extracting(step -> step.getStatus())
                .containsExactly(StepStatus.PENDING, StepStatus.WAITING, StepStatus.WAITING);
        assertThrows(InvalidRequestStateException.class,
                () -> requisitionService.update(created.getId(), request("60000", 5), requesterId));
    }

    @Test
    void anotherUserCannotUpdateOrSubmitTheRequisition() {
        Long requesterId = id("EMP-001");
        Long otherUserId = id("EMP-002");
        RequisitionResponse created = requisitionService.create(request("50000", 5), requesterId);

        assertThrows(ForbiddenActionException.class,
                () -> requisitionService.update(created.getId(), request("60000", 5), otherUserId));
        assertThrows(ForbiddenActionException.class,
                () -> requisitionService.submit(created.getId(), otherUserId));
    }

    @Test
    void cancelsDraftAndRejectsSecondCancellation() {
        Long requesterId = id("EMP-001");
        RequisitionResponse created = requisitionService.create(request("40000", 1), requesterId);

        RequisitionResponse cancelled = requisitionService.cancel(created.getId(), requesterId);

        assertThat(cancelled.getStatus()).isEqualTo("CANCELLED");
        assertThat(requisitionRepository.findById(created.getId()).orElseThrow().getClosedAt()).isNotNull();
        assertThrows(InvalidRequestStateException.class,
                () -> requisitionService.cancel(created.getId(), requesterId));
    }

    @Test
    void requesterManagerAndProcurementSeeTheExpectedRequisitions() {
        Long rahulId = id("EMP-001");
        Long priyaId = id("EMP-002");
        RequisitionResponse rahulRequest = requisitionService.create(request("40000", 1), rahulId);
        RequisitionResponse priyaRequest = requisitionService.create(request("60000", 1), priyaId);

        assertThat(requisitionService.getAll(null, rahulId))
                .extracting(RequisitionResponse::getId)
                .containsExactly(rahulRequest.getId());
        assertThat(requisitionService.getAll("DRAFT", id("MGR-001")))
                .extracting(RequisitionResponse::getId)
                .containsExactly(rahulRequest.getId());
        assertThat(requisitionService.getAll(null, id("PRO-001")))
                .extracting(RequisitionResponse::getId)
                .containsExactlyInAnyOrder(rahulRequest.getId(), priyaRequest.getId());
    }

    @Test
    void cancellingBeforeManagerActsSkipsAllOpenApprovalSteps() {
        Long requesterId = id("EMP-001");
        RequisitionResponse created = requisitionService.create(request("40000", 1), requesterId);
        requisitionService.submit(created.getId(), requesterId);

        RequisitionResponse cancelled = requisitionService.cancel(created.getId(), requesterId);

        assertThat(cancelled.getStatus()).isEqualTo("CANCELLED");
        assertThat(approvalStepRepository.findByRequisition_IdOrderByApprovalLevelAsc(created.getId()))
                .extracting(step -> step.getStatus())
                .containsOnly(StepStatus.SKIPPED);
    }

    @Test
    void returnedRequisitionCanBeEditedAndResubmittedWithFreshApprovalSteps() {
        Long requesterId = id("EMP-001");
        RequisitionResponse created = requisitionService.create(request("40000", 1), requesterId);
        PurchaseRequisition requisition = requisitionRepository.findById(created.getId()).orElseThrow();
        RequisitionResponse submitted = requisitionService.submit(requisition.getId(), requesterId);

        var firstStep = approvalStepRepository
                .findByRequisition_IdOrderByApprovalLevelAsc(submitted.getId()).get(0);
        firstStep.setStatus(StepStatus.RETURNED);
        firstStep.setComments("Please revise");
        requisition.setStatus(RequisitionStatus.RETURNED);
        requisition.setCurrentApprovalLevel(null);
        requisitionRepository.saveAndFlush(requisition);

        RequisitionResponse updated = requisitionService.update(
                requisition.getId(), request("60000", 2), requesterId);
        RequisitionResponse resubmitted = requisitionService.submit(updated.getId(), requesterId);

        assertThat(resubmitted.getStatus()).isEqualTo("PENDING_MANAGER");
        assertThat(resubmitted.getTotalAmount()).isEqualByComparingTo("120000");
        assertThat(approvalStepRepository.findByRequisition_IdOrderByApprovalLevelAsc(updated.getId()))
                .extracting(step -> step.getStatus())
                .containsExactly(StepStatus.PENDING, StepStatus.WAITING, StepStatus.WAITING);
    }

    @Test
    void preferredSupplierMustBeActiveWhenSubmitting() {
        Supplier inactiveSupplier = supplierRepository.findAll().stream()
                .filter(supplier -> supplier.getStatus().name().equals("PENDING_VERIFICATION"))
                .findFirst().orElseThrow();
        RequisitionRequest request = request("50000", 1);
        request.getItems().get(0).setPreferredSupplierId(inactiveSupplier.getId());
        Long requesterId = id("EMP-001");
        RequisitionResponse created = requisitionService.create(request, requesterId);

        assertThrows(InvalidRequestStateException.class,
                () -> requisitionService.submit(created.getId(), requesterId));
    }

    private RequisitionRequest request(String unitPrice, int quantity) {
        RequisitionItemRequest item = new RequisitionItemRequest();
        item.setItemName("Laptop");
        item.setQuantity(BigDecimal.valueOf(quantity));
        item.setEstimatedUnitPrice(new BigDecimal(unitPrice));

        RequisitionRequest request = new RequisitionRequest();
        request.setTitle("Purchase for project team");
        request.setJustification("Required for the project team");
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
