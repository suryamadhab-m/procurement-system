package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.CreatePurchaseOrderRequest;
import com.vidzai.procurement.dto.PoItemRequest;
import com.vidzai.procurement.dto.PurchaseOrderResponse;
import com.vidzai.procurement.entity.PoItem;
import com.vidzai.procurement.entity.PoStatus;
import com.vidzai.procurement.entity.PurchaseOrder;
import com.vidzai.procurement.entity.PurchaseRequisition;
import com.vidzai.procurement.entity.RequisitionItem;
import com.vidzai.procurement.entity.RequisitionStatus;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.SupplierStatus;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Creates purchase orders from approved requisitions and reads them.
 * Status changes after CREATED (send, confirm, receive, close, cancel)
 * are in Shahiti's PurchaseOrderLifecycleService.
 */
@Service
public class PurchaseOrderService {

    private static final String[] CREATORS = {"PROCUREMENT_OFFICER", "ADMIN"};
    private static final String[] VIEWERS = {"PROCUREMENT_OFFICER", "FINANCE", "ADMIN", "MANAGER"};

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final PurchaseRequisitionRepository requisitionRepository;
    private final SupplierRepository supplierRepository;
    private final UserAccessService userAccessService;
    private final PoHistoryService poHistoryService;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;

    public PurchaseOrderService(PurchaseOrderRepository purchaseOrderRepository,
                                PurchaseRequisitionRepository requisitionRepository,
                                SupplierRepository supplierRepository,
                                UserAccessService userAccessService,
                                PoHistoryService poHistoryService,
                                AuditLogService auditLogService,
                                NotificationService notificationService) {
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.requisitionRepository = requisitionRepository;
        this.supplierRepository = supplierRepository;
        this.userAccessService = userAccessService;
        this.poHistoryService = poHistoryService;
        this.auditLogService = auditLogService;
        this.notificationService = notificationService;
    }

    /** Everything here saves together, or nothing saves if any rule fails. */
    @Transactional
    public PurchaseOrderResponse create(CreatePurchaseOrderRequest request, Long userId) {
        // 1. Only procurement officers and admins create purchase orders (403)
        User creator = userAccessService.requireAnyRole(userId, CREATORS);

        // 2. The requisition must exist (404) and be fully approved (409)
        PurchaseRequisition requisition = requisitionRepository.findById(request.getRequisitionId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Requisition with ID " + request.getRequisitionId() + " does not exist"));
        String prNumber = requisition.getPrNumber();
        if (requisition.getStatus() != RequisitionStatus.APPROVED) {
            throw new InvalidRequestStateException("Requisition " + prNumber + " is " + requisition.getStatus()
                    + "; only APPROVED requisitions can become a purchase order");
        }

        // 3. Only one open PO per requisition; a cancelled PO does not count (409)
        if (purchaseOrderRepository.existsByRequisition_IdAndStatusNot(requisition.getId(), PoStatus.CANCELLED)) {
            throw new InvalidRequestStateException("Requisition " + prNumber + " already has a purchase order");
        }

        // 4. The supplier must exist (404) and be ACTIVE (400)
        Supplier supplier = supplierRepository.findById(request.getSupplierId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Supplier with ID " + request.getSupplierId() + " does not exist"));
        if (supplier.getStatus() != SupplierStatus.ACTIVE) {
            throw new BadRequestException("Supplier " + supplier.getSupplierCode() + " is " + supplier.getStatus()
                    + "; only ACTIVE suppliers can receive purchase orders");
        }

        // 5. The PO header
        PurchaseOrder po = new PurchaseOrder();
        po.setPoNumber(nextPoNumber());
        po.setRequisition(requisition);
        po.setSupplier(supplier);
        po.setCreatedBy(creator);
        po.setOrderDate(LocalDate.now());
        po.setExpectedDeliveryDate(request.getExpectedDeliveryDate());
        String terms = trimToNull(request.getPaymentTerms());
        po.setPaymentTerms(terms != null ? terms : supplier.getPaymentTerms());
        po.setDeliveryAddress(trimToNull(request.getDeliveryAddress()));
        po.setStatus(PoStatus.CREATED);

        // 6. The items: each must come from this requisition, once, and not more than was requested
        Map<Long, RequisitionItem> requisitionItems = new HashMap<>();
        for (RequisitionItem item : requisition.getItems()) {
            requisitionItems.put(item.getId(), item);
        }
        Set<Long> used = new HashSet<>();

        for (PoItemRequest line : request.getItems()) {
            RequisitionItem source = requisitionItems.get(line.getRequisitionItemId());
            if (source == null) {
                throw new BadRequestException("Item " + line.getRequisitionItemId()
                        + " does not belong to requisition " + prNumber);
            }
            if (!used.add(source.getId())) {
                throw new BadRequestException("Item " + source.getItemName() + " is listed more than once");
            }
            if (line.getQuantity().compareTo(source.getQuantity()) > 0) {
                throw new BadRequestException("Quantity for " + source.getItemName()
                        + " cannot be more than the requested " + source.getQuantity().stripTrailingZeros().toPlainString());
            }

            PoItem poItem = new PoItem();
            poItem.setRequisitionItem(source);
            poItem.setItemName(source.getItemName());
            poItem.setUnit(source.getUnit());
            poItem.setQuantity(line.getQuantity());
            poItem.setUnitPrice(line.getUnitPrice());
            if (line.getTaxPercent() != null) {
                poItem.setTaxPercent(line.getTaxPercent());
            }
            poItem.calculateLineTotal();
            po.addItem(poItem);
        }

        // 7. Totals: sub-total + GST = grand total
        po.recalculateTotals();
        PurchaseOrder saved = purchaseOrderRepository.saveAndFlush(po);

        // 8. Requisition converted, timeline entry, audit log, notification
        requisition.setStatus(RequisitionStatus.CONVERTED_TO_PO);
        poHistoryService.record(saved, null, PoStatus.CREATED, userId, "Created from " + prNumber);
        auditLogService.log("PURCHASE_ORDER", saved.getId(), "PO_CREATED", userId,
                saved.getPoNumber() + " from " + prNumber + ", total " + saved.getGrandTotal());
        notificationService.notifyUser(requisition.getRequester().getId(), "PO_CREATED",
                "PO created: " + saved.getPoNumber(),
                "Your requisition " + prNumber + " is now purchase order " + saved.getPoNumber()
                        + " with " + supplier.getLegalName() + ".",
                requisition.getId());

        return PurchaseOrderResponse.from(saved);
    }

    /** All POs, newest first, optionally filtered by status. */
    @Transactional(readOnly = true)
    public List<PurchaseOrderResponse> getAll(String statusText, Long userId) {
        userAccessService.requireAnyRole(userId, VIEWERS);
        PoStatus status = parseStatus(statusText);
        List<PurchaseOrder> orders = status == null
                ? purchaseOrderRepository.findAllByOrderByCreatedAtDesc()
                : purchaseOrderRepository.findByStatusOrderByCreatedAtDesc(status);
        return orders.stream().map(PurchaseOrderResponse::from).toList();
    }

    /** One PO: staff roles, or the employee who raised the requisition. */
    @Transactional(readOnly = true)
    public PurchaseOrderResponse getById(Long id, Long userId) {
        User user = userAccessService.requireUser(userId);
        PurchaseOrder po = purchaseOrderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order with ID " + id + " does not exist"));

        boolean staff = Arrays.stream(VIEWERS).anyMatch(user::hasRole);
        boolean requester = po.getRequisition().getRequester().getId().equals(userId);
        if (!staff && !requester) {
            throw new ForbiddenActionException("You can only view purchase orders for your own requisitions");
        }
        return PurchaseOrderResponse.from(po);
    }

    private PoStatus parseStatus(String statusText) {
        if (statusText == null || statusText.isBlank()) {
            return null;
        }
        try {
            return PoStatus.valueOf(statusText.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Unknown purchase order status: " + statusText);
        }
    }

    /** PO-2026-00001, PO-2026-00002, ... (same idea as the PR numbers). */
    private String nextPoNumber() {
        String prefix = "PO-" + LocalDate.now().getYear() + "-";
        long sequence = purchaseOrderRepository.countByPoNumberStartingWith(prefix) + 1;
        return prefix + String.format(Locale.ROOT, "%05d", sequence);
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}