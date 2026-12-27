package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.PoTimelineResponse;
import com.vidzai.procurement.dto.PurchaseOrderResponse;
import com.vidzai.procurement.dto.ReceiptLine;
import com.vidzai.procurement.entity.PoStatus;
import com.vidzai.procurement.entity.PoStatusHistory;
import com.vidzai.procurement.entity.PurchaseOrder;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.event.PoSentEvent;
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
            ApplicationEventPublisher eventPublisher) {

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

    // Supplier confirms that processing has started: CONFIRMED -> PROCESSING
    @Transactional
    public PurchaseOrderResponse startProcessing(Long poId, Long userId) {

        userAccessService.requireAnyRole(userId, "SUPPLIER");

        PurchaseOrder po = getPurchaseOrder(poId);

        var supplierUser = supplierUserRepository.findByUserId(userId)
                .orElseThrow(() -> new InvalidRequestStateException(
                        "Supplier account is not linked to a supplier"));

        if (!supplierUser.getSupplier().getId().equals(po.getSupplier().getId())) {
            throw new InvalidRequestStateException(
                    "You are not authorized to update this purchase order");
        }

        requireStatus(po, PoStatus.CONFIRMED);

        updateStatus(po, PoStatus.PROCESSING, userId,
                "Supplier started processing the purchase order");

        return PurchaseOrderResponse.from(po);
    }

    // Supplier dispatches the PO: PROCESSING -> DISPATCHED
    @Transactional
    public PurchaseOrderResponse markDispatched(
            Long poId, Long userId, String trackingReference) {

        userAccessService.requireAnyRole(userId, "SUPPLIER");

        PurchaseOrder po = getPurchaseOrder(poId);

        var supplierUser = supplierUserRepository.findByUserId(userId)
                .orElseThrow(() -> new InvalidRequestStateException(
                        "Supplier account is not linked to a supplier"));

        if (!supplierUser.getSupplier().getId().equals(po.getSupplier().getId())) {
            throw new InvalidRequestStateException(
                    "You are not authorized to update this purchase order");
        }

        if (trackingReference == null || trackingReference.isBlank()) {
            throw new BadRequestException("Tracking reference is required");
        }

        requireStatus(po, PoStatus.PROCESSING);

        po.setDispatchedAt(LocalDateTime.now());
        po.setTrackingReference(trackingReference);

        updateStatus(po, PoStatus.DISPATCHED, userId,
                "Supplier dispatched the purchase order");

        return PurchaseOrderResponse.from(po);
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

        var requisition = po.getRequisition();

        budgetService.consume(
                requisition.getDepartment().getId(),
                requisition.getTotalAmount(),
                po.getGrandTotal());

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

        PurchaseOrder po = getPurchaseOrder(poId);

        if (userAccessService.hasRole(userId, "SUPPLIER")) {

            var supplierUser = supplierUserRepository.findByUserId(userId)
                    .orElseThrow(() -> new InvalidRequestStateException(
                            "Supplier account is not linked to a supplier"));

            if (!supplierUser.getSupplier().getId().equals(po.getSupplier().getId())) {
                throw new InvalidRequestStateException(
                        "You are not authorized to update this purchase order");
            }

        } else {
            userAccessService.requireAnyRole(
                    userId, "PROCUREMENT_OFFICER", "ADMIN");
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
            po.setDeliveredAt(LocalDateTime.now());
        } else {
            po.setStatus(PoStatus.PARTIALLY_DELIVERED);
        }

        poHistoryService.record(
                po, oldStatus, po.getStatus(), actorId,
                "Goods receipt recorded");

        purchaseOrderRepository.save(po);

        auditLogService.log(
                "PURCHASE_ORDER", po.getId(), "PO_RECEIPT", actorId,
                "Goods receipt recorded. Status: " + po.getStatus());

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
}