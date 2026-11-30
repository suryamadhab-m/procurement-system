package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.RequisitionItemRequest;
import com.vidzai.procurement.dto.RequisitionResponse;
import com.vidzai.procurement.dto.RequisitionRequest;
import com.vidzai.procurement.entity.ApprovalStep;
import com.vidzai.procurement.entity.Category;
import com.vidzai.procurement.entity.Priority;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.RequisitionItem;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.entity.StepStatus;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.SupplierStatus;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.ApprovalStepRepository;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class RequisitionService {

    private static final Set<RequisitionStatus> EDITABLE_STATUSES =
            Set.of(RequisitionStatus.DRAFT, RequisitionStatus.RETURNED);
    private static final Set<RequisitionStatus> CANCELLABLE_STATUSES =
            Set.of(RequisitionStatus.DRAFT, RequisitionStatus.RETURNED, RequisitionStatus.PENDING_MANAGER);

    private final PurchaseRequisitionRepository requisitionRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;
    private final ApprovalStepRepository approvalStepRepository;
    private final UserAccessService userAccessService;
    private final ApprovalEngineService approvalEngineService;
    private final AuditLogService auditLogService;

    public RequisitionService(PurchaseRequisitionRepository requisitionRepository,
                              CategoryRepository categoryRepository,
                              SupplierRepository supplierRepository,
                              ApprovalStepRepository approvalStepRepository,
                              UserAccessService userAccessService,
                              ApprovalEngineService approvalEngineService,
                              AuditLogService auditLogService) {
        this.requisitionRepository = requisitionRepository;
        this.categoryRepository = categoryRepository;
        this.supplierRepository = supplierRepository;
        this.approvalStepRepository = approvalStepRepository;
        this.userAccessService = userAccessService;
        this.approvalEngineService = approvalEngineService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public RequisitionResponse create(RequisitionRequest request, Long userId) {
        User requester = userAccessService.requireUser(userId);
        if (requester.getDepartment() == null) {
            throw new BadRequestException("The requester must belong to a department");
        }

        PurchaseRequisition requisition = new PurchaseRequisition();
        requisition.setPrNumber(nextPrNumber());
        requisition.setRequester(requester);
        requisition.setDepartment(requester.getDepartment());
        applyRequest(requisition, request);

        PurchaseRequisition saved = requisitionRepository.saveAndFlush(requisition);
        auditLogService.log("REQUISITION", saved.getId(), "CREATE", userId, saved.getPrNumber());
        return RequisitionResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<RequisitionResponse> getAll(String statusText, Long userId) {
        User user = userAccessService.requireUser(userId);
        RequisitionStatus status = parseStatus(statusText);
        List<PurchaseRequisition> visible;

        if (user.hasRole("PROCUREMENT_OFFICER") || user.hasRole("FINANCE") || user.hasRole("ADMIN")) {
            visible = status == null
                    ? requisitionRepository.findAllByOrderByCreatedAtDesc()
                    : requisitionRepository.findByStatusOrderByCreatedAtDesc(status);
        } else if (user.hasRole("MANAGER") && user.getDepartment() != null) {
            visible = requisitionRepository.findByDepartment_IdOrderByCreatedAtDesc(user.getDepartment().getId());
        } else {
            visible = requisitionRepository.findByRequester_IdOrderByCreatedAtDesc(userId);
        }

        return visible.stream()
                .filter(requisition -> status == null || requisition.getStatus() == status)
                .map(RequisitionResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public RequisitionResponse getById(Long id, Long userId) {
        User user = userAccessService.requireUser(userId);
        PurchaseRequisition requisition = findExisting(id);
        ensureCanView(requisition, user);
        return RequisitionResponse.from(requisition);
    }

    @Transactional
    public RequisitionResponse update(Long id, RequisitionRequest request, Long userId) {
        PurchaseRequisition requisition = findOwned(id, userId);
        ensureStatus(requisition, EDITABLE_STATUSES, "updated");
        applyRequest(requisition, request);

        PurchaseRequisition saved = requisitionRepository.saveAndFlush(requisition);
        auditLogService.log("REQUISITION", saved.getId(), "UPDATE", userId, saved.getPrNumber());
        return RequisitionResponse.from(saved);
    }

    @Transactional
    public RequisitionResponse submit(Long id, Long userId) {
        PurchaseRequisition requisition = findOwned(id, userId);
        ensureStatus(requisition, EDITABLE_STATUSES, "submitted");
        if (requisition.getItems().isEmpty()) {
            throw new BadRequestException("A requisition must contain at least one item");
        }
        for (RequisitionItem item : requisition.getItems()) {
            Supplier supplier = item.getPreferredSupplier();
            if (supplier != null && supplier.getStatus() != SupplierStatus.ACTIVE) {
                throw new InvalidRequestStateException(
                        "Preferred supplier " + supplier.getSupplierCode() + " is not ACTIVE");
            }
        }

        requisition.setSubmittedAt(LocalDateTime.now());
        requisition.setStatus(RequisitionStatus.SUBMITTED);
        requisitionRepository.saveAndFlush(requisition);
        approvalEngineService.startApproval(requisition);
        auditLogService.log("REQUISITION", requisition.getId(), "SUBMIT", userId, requisition.getPrNumber());
        return RequisitionResponse.from(requisition);
    }

    @Transactional
    public RequisitionResponse cancel(Long id, Long userId) {
        PurchaseRequisition requisition = findOwned(id, userId);
        ensureStatus(requisition, CANCELLABLE_STATUSES, "cancelled");

        List<ApprovalStep> steps =
                approvalStepRepository.findByRequisition_IdOrderByApprovalLevelAsc(requisition.getId());
        if (requisition.getStatus() == RequisitionStatus.PENDING_MANAGER
                && steps.stream().noneMatch(step -> step.getApprovalLevel() == 1
                && step.getStatus() == StepStatus.PENDING && step.getActedBy() == null)) {
            throw new InvalidRequestStateException(
                    "A requisition cannot be cancelled after the manager has acted");
        }
        for (ApprovalStep step : steps) {
            if (step.getStatus() == StepStatus.PENDING || step.getStatus() == StepStatus.WAITING) {
                step.setStatus(StepStatus.SKIPPED);
            }
        }

        requisition.setStatus(RequisitionStatus.CANCELLED);
        requisition.setCurrentApprovalLevel(null);
        requisition.setClosedAt(LocalDateTime.now());
        PurchaseRequisition saved = requisitionRepository.saveAndFlush(requisition);
        auditLogService.log("REQUISITION", saved.getId(), "CANCEL", userId, saved.getPrNumber());
        return RequisitionResponse.from(saved);
    }

    private void applyRequest(PurchaseRequisition requisition, RequisitionRequest request) {
        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Category with ID " + request.getCategoryId() + " does not exist"));

        requisition.setTitle(request.getTitle().trim());
        requisition.setJustification(request.getJustification().trim());
        requisition.setCategory(category);
        requisition.setPriority(request.getPriority() == null ? Priority.MEDIUM : request.getPriority());
        requisition.setNeededBy(request.getNeededBy());

        requisition.clearItems();
        for (RequisitionItemRequest itemRequest : request.getItems()) {
            RequisitionItem item = new RequisitionItem();
            item.setItemName(itemRequest.getItemName().trim());
            item.setSpecification(trimToNull(itemRequest.getSpecification()));
            item.setQuantity(itemRequest.getQuantity());
            item.setUnit(itemRequest.getUnit() == null || itemRequest.getUnit().isBlank()
                    ? "NOS"
                    : itemRequest.getUnit().trim());
            item.setEstimatedUnitPrice(itemRequest.getEstimatedUnitPrice());
            if (itemRequest.getPreferredSupplierId() != null) {
                Supplier supplier = supplierRepository.findById(itemRequest.getPreferredSupplierId())
                        .orElseThrow(() -> new ResourceNotFoundException(
                                "Supplier with ID " + itemRequest.getPreferredSupplierId() + " does not exist"));
                item.setPreferredSupplier(supplier);
            }
            item.calculateLineTotal();
            requisition.addItem(item);
        }
        requisition.recalculateTotal();
    }

    private PurchaseRequisition findOwned(Long id, Long userId) {
        User user = userAccessService.requireUser(userId);
        PurchaseRequisition requisition = findExisting(id);
        if (!requisition.getRequester().getId().equals(user.getId())) {
            throw new ForbiddenActionException("You can only change requisitions that you created");
        }
        return requisition;
    }

    private PurchaseRequisition findExisting(Long id) {
        return requisitionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Requisition with ID " + id + " does not exist"));
    }

    private void ensureCanView(PurchaseRequisition requisition, User user) {
        if (user.hasRole("PROCUREMENT_OFFICER") || user.hasRole("FINANCE") || user.hasRole("ADMIN")) {
            return;
        }
        if (user.hasRole("MANAGER") && user.getDepartment() != null
                && requisition.getDepartment().getId().equals(user.getDepartment().getId())) {
            return;
        }
        if (!requisition.getRequester().getId().equals(user.getId())) {
            throw new ForbiddenActionException("You can only view requisitions you are allowed to access");
        }
    }

    private void ensureStatus(PurchaseRequisition requisition,
                              Set<RequisitionStatus> allowed,
                              String action) {
        if (!allowed.contains(requisition.getStatus())) {
            throw new InvalidRequestStateException("Requisition " + requisition.getPrNumber()
                    + " cannot be " + action + " while its status is " + requisition.getStatus());
        }
    }

    private RequisitionStatus parseStatus(String statusText) {
        if (statusText == null || statusText.isBlank()) {
            return null;
        }
        try {
            return RequisitionStatus.valueOf(statusText.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Unknown requisition status: " + statusText);
        }
    }

    private String nextPrNumber() {
        int year = LocalDate.now().getYear();
        String prefix = "PR-" + year + "-";
        long sequence = requisitionRepository.countByPrNumberStartingWith(prefix) + 1;
        return prefix + String.format(Locale.ROOT, "%05d", sequence);
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
