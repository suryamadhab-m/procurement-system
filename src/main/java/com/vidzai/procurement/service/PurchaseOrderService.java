package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.AutoPoPlan;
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
import com.vidzai.procurement.entity.SupplierProduct;
import com.vidzai.procurement.entity.SupplierStatus;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.event.PoSentEvent;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.PurchaseRequisitionRepository;
import com.vidzai.procurement.repository.SupplierProductRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
 * create()          - manual PO by a procurement officer (status CREATED)
 * createAutomatic() - Milestone 4: PO made by the system on final approval (status SENT)
 * Status changes after that (confirm, receive, close, cancel)
 * are in Shahiti's PurchaseOrderLifecycleService.
 */
@Service
public class PurchaseOrderService {

    private static final String[] CREATORS = {"PROCUREMENT_OFFICER", "ADMIN"};
    private static final String[] VIEWERS = {"PROCUREMENT_OFFICER", "FINANCE", "ADMIN", "MANAGER"};

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final PurchaseRequisitionRepository requisitionRepository;
    private final SupplierRepository supplierRepository;
    private final SupplierProductRepository supplierProductRepository;
    private final UserAccessService userAccessService;
    private final PoHistoryService poHistoryService;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;
    private final ApplicationEventPublisher eventPublisher;

    public PurchaseOrderService(PurchaseOrderRepository purchaseOrderRepository,
                                PurchaseRequisitionRepository requisitionRepository,
                                SupplierRepository supplierRepository,
                                SupplierProductRepository supplierProductRepository,
                                UserAccessService userAccessService,
                                PoHistoryService poHistoryService,
                                AuditLogService auditLogService,
                                NotificationService notificationService,
                                ApplicationEventPublisher eventPublisher) {
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.requisitionRepository = requisitionRepository;
        this.supplierRepository = supplierRepository;
        this.supplierProductRepository = supplierProductRepository;
        this.userAccessService = userAccessService;
        this.poHistoryService = poHistoryService;
        this.auditLogService = auditLogService;
        this.notificationService = notificationService;
        this.eventPublisher = eventPublisher;
    }

    // ------------------------------------------------------------------ manual PO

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

        // 3. Approved, and only one open PO per requisition (409)
        checkCanBecomePo(requisition);

        // 4. The supplier must exist (404) and be ACTIVE (400)
        Supplier supplier = supplierRepository.findById(request.getSupplierId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Supplier with ID " + request.getSupplierId() + " does not exist"));
        checkSupplierActive(supplier);

        // 5. The PO header
        PurchaseOrder po = newHeader(requisition, supplier, creator);
        po.setExpectedDeliveryDate(request.getExpectedDeliveryDate());
        String terms = trimToNull(request.getPaymentTerms());
        po.setPaymentTerms(terms != null ? terms : supplier.getPaymentTerms());
        String typedAddress = trimToNull(request.getDeliveryAddress());
        if (typedAddress != null) {
            po.setDeliveryAddress(typedAddress);   // otherwise keep the department default from newHeader
        }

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
            po.addItem(newItem(source, line.getQuantity(), line.getUnitPrice(), line.getTaxPercent()));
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

    // ------------------------------------------------------------------ automatic PO (Milestone 4)

    /**
     * Builds and sends a PO for an approved requisition, using the supplier and catalog
     * prices chosen by automatic supplier selection. Reserves the supplier's stock.
     * The final approver is recorded as the creator. Ends in status SENT and publishes
     * PoSentEvent so the supplier is emailed.
     */
    @Transactional
    public PurchaseOrderResponse createAutomatic(PurchaseRequisition requisition, AutoPoPlan plan, Long actorId) {
        String prNumber = requisition.getPrNumber();
        checkCanBecomePo(requisition);
        Supplier supplier = plan.supplier();
        checkSupplierActive(supplier);
        User actor = userAccessService.requireUser(actorId);

        // Header: delivery date from the catalog lead time, the supplier's own payment terms
        PurchaseOrder po = newHeader(requisition, supplier, actor);
        po.setExpectedDeliveryDate(LocalDate.now().plusDays(plan.leadDays()));
        po.setPaymentTerms(supplier.getPaymentTerms());
        po.setAutoGenerated(true);
        po.setSelectionScore(plan.score().setScale(2, RoundingMode.HALF_UP));
        po.setSelectionNote(plan.note());

        // Every requisition item, full quantity, at the catalog price, 18% GST
        for (RequisitionItem source : requisition.getItems()) {
            BigDecimal unitPrice = plan.unitPrices().get(source.getId());
            if (unitPrice == null) {
                throw new BadRequestException("No catalog price for " + source.getItemName());
            }
            reserveStock(supplier, source);
            po.addItem(newItem(source, source.getQuantity(), unitPrice, null));
        }
        po.recalculateTotals();
        PurchaseOrder saved = purchaseOrderRepository.saveAndFlush(po);

        // Timeline: created, then sent straight away
        poHistoryService.record(saved, null, PoStatus.CREATED, actorId,
                "Created automatically from " + prNumber);
        saved.setStatus(PoStatus.SENT);
        poHistoryService.record(saved, PoStatus.CREATED, PoStatus.SENT, actorId,
                "Sent to supplier automatically");

        requisition.setStatus(RequisitionStatus.CONVERTED_TO_PO);
        auditLogService.log("PURCHASE_ORDER", saved.getId(), "PO_AUTO_CREATED", actorId,
                saved.getPoNumber() + " for " + supplier.getSupplierCode() + " from " + prNumber
                        + ", total " + saved.getGrandTotal() + ". " + plan.note());

        String message = saved.getPoNumber() + " was created automatically for " + supplier.getLegalName()
                + " (total Rs " + saved.getGrandTotal() + ") and sent to the supplier.";
        notificationService.notifyUser(requisition.getRequester().getId(), "PO_CREATED",
                "PO created: " + saved.getPoNumber(), message, requisition.getId());
        notificationService.notifyRole("PROCUREMENT_OFFICER", "PO_AUTO_CREATED",
                "Automatic PO: " + saved.getPoNumber(), message, requisition.getId());

        // Amar's listener emails the supplier after this transaction commits
        eventPublisher.publishEvent(new PoSentEvent(saved.getId()));
        return PurchaseOrderResponse.from(saved);
    }

    // ------------------------------------------------------------------ reading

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

    // ------------------------------------------------------------------ helpers

    /** 409 unless the requisition is APPROVED and has no open PO (a cancelled PO does not count). */
    private void checkCanBecomePo(PurchaseRequisition requisition) {
        String prNumber = requisition.getPrNumber();
        if (requisition.getStatus() != RequisitionStatus.APPROVED) {
            throw new InvalidRequestStateException("Requisition " + prNumber + " is " + requisition.getStatus()
                    + "; only APPROVED requisitions can become a purchase order");
        }
        if (purchaseOrderRepository.existsByRequisition_IdAndStatusNot(requisition.getId(), PoStatus.CANCELLED)) {
            throw new InvalidRequestStateException("Requisition " + prNumber + " already has a purchase order");
        }
    }

    /** 400 unless the supplier is ACTIVE. */
    private void checkSupplierActive(Supplier supplier) {
        if (supplier.getStatus() != SupplierStatus.ACTIVE) {
            throw new BadRequestException("Supplier " + supplier.getSupplierCode() + " is " + supplier.getStatus()
                    + "; only ACTIVE suppliers can receive purchase orders");
        }
    }

    /** The parts of the PO header that are the same for manual and automatic POs. */
    private PurchaseOrder newHeader(PurchaseRequisition requisition, Supplier supplier, User creator) {
        PurchaseOrder po = new PurchaseOrder();
        po.setPoNumber(nextPoNumber());
        po.setRequisition(requisition);
        po.setSupplier(supplier);
        po.setCreatedBy(creator);
        po.setOrderDate(LocalDate.now());
        po.setStatus(PoStatus.CREATED);
        po.setDeliveryAddress(defaultDeliveryAddress(requisition));
        return po;
    }

    /**
     * Where the goods go when nobody typed an address (automatic PO, RFQ award, blank field):
     * the requesting department at the head office, e.g. "IT department, Head office".
     */
    private String defaultDeliveryAddress(PurchaseRequisition requisition) {
        if (requisition.getDepartment() == null || requisition.getDepartment().getName() == null) {
            return "Head office (stores)";
        }
        return requisition.getDepartment().getName() + " department, Head office";
    }

    /** One PO line copied from a requisition item. taxPercent null = the default 18%. */
    private PoItem newItem(RequisitionItem source, BigDecimal quantity, BigDecimal unitPrice, BigDecimal taxPercent) {
        PoItem poItem = new PoItem();
        poItem.setRequisitionItem(source);
        poItem.setItemName(source.getItemName());
        poItem.setUnit(source.getUnit());
        poItem.setQuantity(quantity);
        poItem.setUnitPrice(unitPrice);
        if (taxPercent != null) {
            poItem.setTaxPercent(taxPercent);
        }
        poItem.calculateLineTotal();
        return poItem;
    }

    /** Takes the ordered quantity out of the supplier's catalog stock (400 if not enough). */
    private void reserveStock(Supplier supplier, RequisitionItem item) {
        SupplierProduct product = supplierProductRepository
                .findBySupplier_IdAndItemNameIgnoreCaseAndActiveTrue(supplier.getId(), item.getItemName().trim())
                .orElseThrow(() -> new BadRequestException(
                        supplier.getSupplierCode() + " does not sell " + item.getItemName()));
        if (product.getAvailableQty().compareTo(item.getQuantity()) < 0) {
            throw new BadRequestException(supplier.getSupplierCode() + " has only "
                    + product.getAvailableQty().stripTrailingZeros().toPlainString() + " " + item.getItemName()
                    + " in stock");
        }
        product.setAvailableQty(product.getAvailableQty().subtract(item.getQuantity()));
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