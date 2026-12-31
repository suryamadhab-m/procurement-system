package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.AutoPoPlan;
import com.vidzai.procurement.dto.PurchaseOrderResponse;
import com.vidzai.procurement.entity.PoStatus;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import com.vidzai.procurement.service.SupplierSelectionService.SelectionResult;
import com.vidzai.procurement.service.SupplierSelectionService.SupplierScore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Milestone 4: turns a fully approved requisition into a purchase order with no clicks.
 * Asks SupplierSelectionService for the best supplier, then PurchaseOrderService.createAutomatic
 * builds, sends and emails the PO. If no supplier stocks every item, the procurement team is told
 * to create the PO by hand.
 * Also runs again when a supplier rejects the PO: suppliers whose PO for this requisition was
 * cancelled or rejected are skipped, so the next best supplier is chosen.
 */
@Service
public class AutoPurchaseOrderService {

    private final PurchaseRequisitionRepository requisitionRepository;
    private final SupplierSelectionService selectionService;
    private final PurchaseOrderService purchaseOrderService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;
    private final PurchaseOrderRepository purchaseOrderRepository;

    public AutoPurchaseOrderService(PurchaseRequisitionRepository requisitionRepository,
                                    SupplierSelectionService selectionService,
                                    PurchaseOrderService purchaseOrderService,
                                    NotificationService notificationService,
                                    AuditLogService auditLogService,
                                    PurchaseOrderRepository purchaseOrderRepository) {
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.requisitionRepository = requisitionRepository;
        this.selectionService = selectionService;
        this.purchaseOrderService = purchaseOrderService;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    /**
     * Creates the automatic PO for an APPROVED requisition.
     * Empty when the requisition is not APPROVED (for example it already has a PO)
     * or when no supplier can supply every item.
     */
    @Transactional
    public Optional<PurchaseOrderResponse> generateFor(Long requisitionId, Long approverId) {
        PurchaseRequisition requisition = requisitionRepository.findById(requisitionId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Requisition with ID " + requisitionId + " does not exist"));
        if (requisition.getStatus() != RequisitionStatus.APPROVED) {
            return Optional.empty();
        }

        // Suppliers that already had a PO for this requisition cancelled or rejected are not chosen again
        Set<Long> excluded = purchaseOrderRepository.findByRequisition_IdOrderByCreatedAtDesc(requisition.getId())
                .stream()
                .filter(po -> po.getStatus() == PoStatus.CANCELLED)
                .map(po -> po.getSupplier().getId())
                .collect(Collectors.toSet());

        Optional<SelectionResult> selection = selectionService.select(requisition, excluded);
        if (selection.isEmpty()) {
            auditLogService.log("REQUISITION", requisition.getId(), "AUTO_PO_SKIPPED", approverId,
                    excluded.isEmpty()
                            ? "No active supplier in the category has every item in stock"
                            : "No other active supplier in the category has every item in stock");
            notificationService.notifyRole("PROCUREMENT_OFFICER", "AUTO_PO_FAILED",
                    "Choose a supplier: " + requisition.getPrNumber(),
                    (excluded.isEmpty() ? "No supplier" : "No other supplier")
                            + " in the catalog has every item of " + requisition.getPrNumber()
                            + " in stock. Please create the purchase order by hand.",
                    requisition.getId());
            return Optional.empty();
        }

        SelectionResult result = selection.get();
        SupplierScore winner = result.winner();
        AutoPoPlan plan = new AutoPoPlan(winner.supplier(), result.unitPrices(), winner.leadDays(),
                BigDecimal.valueOf(winner.score()), result.note());
        return Optional.of(purchaseOrderService.createAutomatic(requisition, plan, approverId));
    }

    /** Tells the procurement team that the automatic PO failed for an unexpected reason. */
    @Transactional
    public void reportFailure(Long requisitionId, String reason) {
        auditLogService.log("REQUISITION", requisitionId, "AUTO_PO_FAILED", null, reason);
        notificationService.notifyRole("PROCUREMENT_OFFICER", "AUTO_PO_FAILED",
                "Automatic PO failed",
                "Please create the purchase order by hand. Reason: " + reason, requisitionId);
    }
}