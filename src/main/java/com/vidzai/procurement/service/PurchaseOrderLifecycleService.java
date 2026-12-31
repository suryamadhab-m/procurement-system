package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.PoTimelineResponse;
import com.vidzai.procurement.dto.PurchaseOrderResponse;
import com.vidzai.procurement.dto.ReceiptLine;
import com.vidzai.procurement.entity.PoStatus;
import com.vidzai.procurement.entity.PoStatusHistory;
import com.vidzai.procurement.entity.PurchaseOrder;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.event.PoSentEvent;
import com.vidzai.procurement.event.RequisitionApprovedEvent;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.PoStatusHistoryRepository;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.SupplierUserRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class PurchaseOrderLifecycleService {

    private final PoStatusHistoryRepository poStatusHistoryRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final PurchaseRequisitionRepository requisitionRepository;
    private final UserAccessService userAccessService;
    private final PoHistoryService poHistoryService;
    private final BudgetService budgetService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;
    private final SupplierUserRepository supplierUserRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final GoodsReturnService goodsReturnService;   // a PO with an open return cannot be closed
    private final com.vidzai.procurement.repository.SupplierProductRepository supplierProductRepository;

    public PurchaseOrderLifecycleService(
            PurchaseOrderRepository purchaseOrderRepository,
            PurchaseRequisitionRepository requisitionRepository,
            UserAccessService userAccessService,
            PoHistoryService poHistoryService,
            BudgetService budgetService,
            PoStatusHistoryRepository poStatusHistoryRepository,
            NotificationService notificationService,
            AuditLogService auditLogService,
            SupplierUserRepository supplierUserRepository,
            ApplicationEventPublisher eventPublisher,
            GoodsReturnService goodsReturnService,
            com.vidzai.procurement.repository.SupplierProductRepository supplierProductRepository) {
        this.goodsReturnService = goodsReturnService;
        this.supplierProductRepository = supplierProductRepository;

        this.purchaseOrderRepository = purchaseOrderRepository;
        this.requisitionRepository = requisitionRepository;
        this.userAccessService = userAccessService;
        this.poHistoryService = poHistoryService;
        this.budgetService = budgetService;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
        this.poStatusHistoryRepository = poStatusHistoryRepository;
        this.supplierUserRepository = supplierUserRepository;
        this.eventPublisher = eventPublisher;
    }

    // 1. Send PO: CREATED -> SENT
    @Transactional
    public PurchaseOrderResponse sendPo(Long poId, Long userId) {

        userAccessService.requireAnyRole(
                userId, "PROCUREMENT_OFFICER", "ADMIN");

        PurchaseOrder po = getPurchaseOrder(poId);

        requireStatus(po, PoStatus.CREATED);

        updateStatus(po, PoStatus.SENT, userId, "Purchase order sent");

        auditLogService.log(
                "PURCHASE_ORDER", poId, "PO_SENT", userId,
                "Purchase order sent to supplier " + po.getSupplier().getLegalName());

        notifyRequester(po, "PO_SENT",
                "Purchase order sent",
                "Your purchase order " + po.getPoNumber() + " has been sent.");

        // Publish event for supplier email and portal notification.
        eventPublisher.publishEvent(new PoSentEvent(po.getId()));

        return PurchaseOrderResponse.from(po);
    }

    // 2. Confirm PO: SENT -> CONFIRMED
    @Transactional
    public PurchaseOrderResponse confirmPo(Long poId, Long userId) {

        userAccessService.requireAnyRole(
                userId, "PROCUREMENT_OFFICER", "ADMIN");

        PurchaseOrder po = getPurchaseOrder(poId);

        requireStatus(po, PoStatus.SENT);

        po.setSupplierConfirmedAt(LocalDateTime.now());

        updateStatus(po, PoStatus.CONFIRMED, userId,
                "Supplier confirmed the purchase order");

        auditLogService.log(
                "PURCHASE_ORDER", poId, "PO_CONFIRMED", userId,
                "Supplier confirmed PO " + po.getPoNumber());

        notifyRequester(po, "PO_CONFIRMED",
                "Supplier confirmed",
                "Supplier confirmed your purchase order " + po.getPoNumber());

        return PurchaseOrderResponse.from(po);
    }

    @Transactional
    public PurchaseOrderResponse acceptBySupplier(Long poId, Long userId) {
        PurchaseOrder po = getSupplierOrder(poId, userId);
        requireStatus(po, PoStatus.SENT);
        po.setSupplierConfirmedAt(LocalDateTime.now());
        updateStatus(po, PoStatus.CONFIRMED, userId,
                "Supplier accepted the purchase order");
        auditLogService.log("PURCHASE_ORDER", poId, "SUPPLIER_PO_ACCEPTED", userId,
                "Supplier accepted PO " + po.getPoNumber());
        notifyRole(po, "PROCUREMENT_OFFICER", "SUPPLIER_PO_ACCEPTED",
                "Supplier accepted purchase order",
                "Supplier accepted purchase order " + po.getPoNumber());
        return PurchaseOrderResponse.from(po);
    }

    /**
     * The supplier rejects a sent PO (for example it cannot supply it): SENT -> CANCELLED.
     * The reserved stock goes back, the requisition returns to APPROVED, and after this commits the
     * automatic selection runs again without this supplier. If no other supplier fits, Procurement is told
     * to create the PO by hand.
     */
    @Transactional
    public PurchaseOrderResponse rejectBySupplier(Long poId, Long userId, String reason) {
        PurchaseOrder po = getSupplierOrder(poId, userId);
        requireStatus(po, PoStatus.SENT);
        String why = reason == null ? "" : reason.trim();
        if (why.isEmpty()) {
            throw new BadRequestException("Give a reason for rejecting the order");
        }

        updateStatus(po, PoStatus.CANCELLED, userId, "Rejected by supplier: " + why);
        releaseReservedStock(po);
        var requisition = po.getRequisition();
        requisition.setStatus(RequisitionStatus.APPROVED);
        requisitionRepository.save(requisition);

        String supplierName = po.getSupplier().getLegalName();
        auditLogService.log("PURCHASE_ORDER", poId, "SUPPLIER_PO_REJECTED", userId,
                supplierName + " rejected PO " + po.getPoNumber() + ": " + why);
        notifyRole(po, "PROCUREMENT_OFFICER", "SUPPLIER_PO_REJECTED",
                "Supplier rejected " + po.getPoNumber(),
                supplierName + " rejected purchase order " + po.getPoNumber() + ". Reason: " + why
                        + ". The system is choosing another supplier for " + requisition.getPrNumber() + ".");
        notifyRequester(po, "SUPPLIER_PO_REJECTED",
                "Finding another supplier",
                "The supplier could not take purchase order " + po.getPoNumber()
                        + ". Another supplier is being chosen for " + requisition.getPrNumber() + ".");

        // Same path as a final approval: the automatic PO runs after commit, skipping cancelled suppliers.
        // The new PO is recorded as created by the same person as the rejected one.
        eventPublisher.publishEvent(new RequisitionApprovedEvent(requisition.getId(), po.getCreatedBy().getId()));
        return PurchaseOrderResponse.from(po);
    }

    // Supplier confirms that processing has started: CONFIRMED -> PROCESSING
    @Transactional
    public PurchaseOrderResponse startProcessing(Long poId, Long userId) {
        PurchaseOrder po = getSupplierOrder(poId, userId);

        requireStatus(po, PoStatus.CONFIRMED);

        updateStatus(po, PoStatus.PROCESSING, userId,
                "Supplier started processing the purchase order");
        auditLogService.log("PURCHASE_ORDER", poId, "SUPPLIER_PO_PROCESSING", userId,
                "Supplier started processing PO " + po.getPoNumber());
        notifyRole(po, "PROCUREMENT_OFFICER", "SUPPLIER_PO_PROCESSING",
                "Supplier started processing",
                "Supplier started processing purchase order " + po.getPoNumber());

        return PurchaseOrderResponse.from(po);
    }

    // Supplier dispatches the PO: PROCESSING -> DISPATCHED
    @Transactional
    public PurchaseOrderResponse markDispatched(
            Long poId, Long userId, String trackingReference) {
        PurchaseOrder po = getSupplierOrder(poId, userId);

        if (trackingReference == null || trackingReference.isBlank()) {
            throw new BadRequestException("Tracking reference is required");
        }

        requireStatus(po, PoStatus.PROCESSING);

        po.setDispatchedAt(LocalDateTime.now());
        po.setTrackingReference(trackingReference);

        updateStatus(po, PoStatus.DISPATCHED, userId,
                "Supplier dispatched the purchase order");
        auditLogService.log("PURCHASE_ORDER", poId, "SUPPLIER_PO_DISPATCHED", userId,
                "Supplier dispatched PO " + po.getPoNumber()
                        + " with tracking reference " + trackingReference);
        notifyRole(po, "PROCUREMENT_OFFICER", "SUPPLIER_PO_DISPATCHED",
                "Supplier dispatched the order",
                "Supplier dispatched purchase order " + po.getPoNumber());
        notifyRequester(po, "PO_DISPATCHED",
                "Purchase order dispatched",
                "Purchase order " + po.getPoNumber() + " has been dispatched.");

        return PurchaseOrderResponse.from(po);
    }

    private PurchaseOrder getSupplierOrder(Long poId, Long userId) {
        userAccessService.requireAnyRole(userId, "SUPPLIER");
        var supplierUser = supplierUserRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier account not found"));
        return purchaseOrderRepository.findByIdAndSupplier_Id(
                        poId, supplierUser.getSupplier().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found"));
    }

    private void notifyRole(
            PurchaseOrder po, String role, String type, String title, String message) {
        notificationService.notifyRole(
                role, type, title, message, po.getRequisition().getId());
    }

    // 3. Cancel PO: CREATED / SENT / CONFIRMED -> CANCELLED
    @Transactional
    public PurchaseOrderResponse cancelPo(
            Long poId, Long userId, String remarks) {

        userAccessService.requireAnyRole(
                userId, "PROCUREMENT_OFFICER", "ADMIN");

        if (remarks == null || remarks.isBlank()) {
            throw new BadRequestException(
                    "Remarks are required to cancel a purchase order");
        }

        PurchaseOrder po = getPurchaseOrder(poId);

        if (po.getStatus() != PoStatus.CREATED
                && po.getStatus() != PoStatus.SENT
                && po.getStatus() != PoStatus.CONFIRMED) {

            throw new InvalidRequestStateException(
                    "Purchase order cannot be cancelled from status " + po.getStatus());
        }

        PoStatus oldStatus = po.getStatus();

        po.setStatus(PoStatus.CANCELLED);

        poHistoryService.record(
                po, oldStatus, PoStatus.CANCELLED, userId, remarks);

        releaseReservedStock(po);

        var requisition = po.getRequisition();
        requisition.setStatus(RequisitionStatus.APPROVED);

        requisitionRepository.save(requisition);
        purchaseOrderRepository.save(po);

        auditLogService.log(
                "PURCHASE_ORDER", poId, "PO_CANCELLED", userId, remarks);

        notifyRequester(po, "PO_CANCELLED",
                "Purchase order cancelled",
                "Your purchase order " + po.getPoNumber() + " was cancelled.");

        return PurchaseOrderResponse.from(po);
    }

    // 4. Close PO: DELIVERED -> CLOSED
    @Transactional
    public PurchaseOrderResponse closePo(Long poId, Long userId) {

        userAccessService.requireAnyRole(
                userId, "PROCUREMENT_OFFICER", "ADMIN");

        PurchaseOrder po = getPurchaseOrder(poId);

        requireStatus(po, PoStatus.DELIVERED);
        goodsReturnService.requireNoOpenReturns(po.getId());

        var requisition = po.getRequisition();

        // Spent = the goods kept (returned goods on a credit note are not spent), with GST
        budgetService.consume(
                requisition.getDepartment().getId(),
                requisition.getTotalAmount(),
                goodsReturnService.keptValue(po));

        updateStatus(po, PoStatus.CLOSED, userId,
                "Purchase order closed");

        auditLogService.log(
                "PURCHASE_ORDER", poId, "PO_CLOSED", userId,
                "Purchase order closed and budget consumed");

        notifyRequester(po, "PO_CLOSED",
                "Purchase order closed",
                "Your purchase order " + po.getPoNumber() + " is now closed.");

        return PurchaseOrderResponse.from(po);
    }

    // Find PO or throw 404.
    private PurchaseOrder getPurchaseOrder(Long poId) {

        return purchaseOrderRepository.findById(poId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Purchase order with ID " + poId + " not found"));
    }

    // Check expected status.
    private void requireStatus(PurchaseOrder po, PoStatus expected) {

        if (po.getStatus() != expected) {
            throw new InvalidRequestStateException(
                    "Expected status " + expected +
                            " but current status is " + po.getStatus());
        }
    }

    // Common status update and history recording.
    private void updateStatus(
            PurchaseOrder po,
            PoStatus newStatus,
            Long userId,
            String remarks) {

        PoStatus oldStatus = po.getStatus();

        po.setStatus(newStatus);

        poHistoryService.record(
                po, oldStatus, newStatus, userId, remarks);

        purchaseOrderRepository.save(po);
    }

    // Notify the employee who created the requisition.
    private void notifyRequester(
            PurchaseOrder po,
            String type,
            String title,
            String message) {

        Long requesterId = po.getRequisition()
                .getRequester().getId();

        notificationService.notifyUser(
                requesterId,
                type,
                title,
                message,
                po.getRequisition().getId());
    }

    // 5. Record goods received for a purchase order.
    @Transactional
    public PurchaseOrderResponse receiveGoods(
            Long poId,
            Long userId,
            List<ReceiptLine> receiptLines) {

        boolean supplier = userAccessService.hasRole(userId, "SUPPLIER");
        PurchaseOrder po;
        if (supplier) {
            po = getSupplierOrder(poId, userId);
        } else {
            userAccessService.requireAnyRole(
                    userId, "PROCUREMENT_OFFICER", "ADMIN");
            po = getPurchaseOrder(poId);
        }

        if (supplier) {
            if (po.getStatus() != PoStatus.DISPATCHED
                    && po.getStatus() != PoStatus.PARTIALLY_DELIVERED) {
                throw new InvalidRequestStateException(
                        "A supplier can record deliveries only after dispatch");
            }
        }

        if (po.getStatus() != PoStatus.CONFIRMED
                && po.getStatus() != PoStatus.DISPATCHED
                && po.getStatus() != PoStatus.PARTIALLY_DELIVERED) {

            throw new InvalidRequestStateException(
                    "Goods can only be received for CONFIRMED, DISPATCHED or PARTIALLY_DELIVERED orders");
        }

        return applyDelivery(po, receiptLines, userId);
    }

    @Transactional
    public PurchaseOrderResponse applyDelivery(
            PurchaseOrder po,
            List<ReceiptLine> receiptLines,
            Long actorId) {

        if (receiptLines == null || receiptLines.isEmpty()) {
            throw new BadRequestException(
                    "At least one receipt line is required");
        }

        for (var line : receiptLines) {

            if (line.getPoItemId() == null
                    || line.getQuantityReceived() == null
                    || line.getQuantityReceived().signum() <= 0) {

                throw new BadRequestException(
                        "Item ID and a positive received quantity are required");
            }

            var item = po.getItems().stream()
                    .filter(i -> i.getId().equals(line.getPoItemId()))
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "PO item " + line.getPoItemId() + " not found in this order"));

            var newReceivedQuantity = item.getReceivedQuantity()
                    .add(line.getQuantityReceived());

            if (newReceivedQuantity.compareTo(item.getQuantity()) > 0) {
                throw new BadRequestException(
                        "Received quantity cannot exceed ordered quantity for "
                                + item.getItemName());
            }

            item.setReceivedQuantity(newReceivedQuantity);
        }

        PoStatus oldStatus = po.getStatus();

        boolean allReceived = po.getItems().stream()
                .allMatch(item ->
                        item.getReceivedQuantity().compareTo(item.getQuantity()) >= 0);

        if (allReceived) {
            po.setStatus(PoStatus.DELIVERED);
            if (po.getDeliveredAt() == null) {          // a later replacement keeps the first delivery date
                po.setDeliveredAt(LocalDateTime.now());
            }
        } else {
            po.setStatus(PoStatus.PARTIALLY_DELIVERED);
        }

        // An accepted replacement closes itself once its item is fully received again
        goodsReturnService.closeDeliveredReplacements(po, actorId);

        poHistoryService.record(
                po, oldStatus, po.getStatus(), actorId,
                "Goods receipt recorded");

        purchaseOrderRepository.save(po);

        auditLogService.log(
                "PURCHASE_ORDER", po.getId(), "PO_RECEIPT", actorId,
                "Goods receipt recorded. Status: " + po.getStatus());

        notifyRole(po, "PROCUREMENT_OFFICER", "PO_RECEIPT",
                "Purchase order delivery recorded",
                "Delivery recorded for purchase order " + po.getPoNumber()
                        + ". Current status: " + po.getStatus());
        notifyRequester(po, "PO_RECEIPT",
                "Goods received",
                "Goods received for purchase order " + po.getPoNumber()
                        + ". Current status: " + po.getStatus());

        return PurchaseOrderResponse.from(po);
    }

    // 6. Get PO timeline.
    @Transactional(readOnly = true)
    public List<PoTimelineResponse> getTimeline(Long poId) {

        getPurchaseOrder(poId);

        List<PoStatusHistory> history =
                poStatusHistoryRepository.findByPurchaseOrder_IdOrderByIdAsc(poId);

        return history.stream().map(record -> {

            PoTimelineResponse response = new PoTimelineResponse();

            response.setFromStatus(record.getFromStatus());
            response.setToStatus(record.getToStatus());

            response.setChangedBy(
                    record.getChangedBy() != null
                            ? record.getChangedBy().getId()
                            : null);

            response.setRemarks(record.getRemarks());
            response.setChangedAt(record.getChangedAt());

            return response;

        }).toList();
    }

    // 7. Send PO reminder.
    @Transactional
    public String sendReminder(Long poId, Long userId) {

        userAccessService.requireAnyRole(
                userId, "PROCUREMENT_OFFICER", "ADMIN");

        PurchaseOrder po = getPurchaseOrder(poId);

        if (po.getStatus() != PoStatus.SENT
                && po.getStatus() != PoStatus.CONFIRMED
                && po.getStatus() != PoStatus.PARTIALLY_DELIVERED) {

            throw new InvalidRequestStateException(
                    "Reminder cannot be sent for PO with status " + po.getStatus());
        }

        String message = "Reminder to " + po.getSupplier().getLegalName()
                + " for pending items in PO " + po.getPoNumber();

        auditLogService.log(
                "PURCHASE_ORDER",
                poId,
                "PO_REMINDER_SENT",
                userId,
                message);

        return message;
    }

    /**
     * An automatic PO took the quantities out of the supplier's catalog stock when it was created.
     * If that PO is cancelled, the stock goes back so the items can be ordered again.
     */
    private void releaseReservedStock(PurchaseOrder po) {
        if (!po.isAutoGenerated()) {
            return;
        }
        po.getItems().forEach(item -> supplierProductRepository
                .findBySupplier_IdAndItemNameIgnoreCaseAndActiveTrue(po.getSupplier().getId(), item.getItemName().trim())
                .ifPresent(product -> product.setAvailableQty(product.getAvailableQty().add(item.getQuantity()))));
    }
}
