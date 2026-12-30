package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.GoodsReturnResponse;
import com.vidzai.procurement.dto.ReturnCreate;
import com.vidzai.procurement.dto.ReturnDecision;
import com.vidzai.procurement.entity.GoodsReturn;
import com.vidzai.procurement.entity.PoItem;
import com.vidzai.procurement.entity.PoStatus;
import com.vidzai.procurement.entity.PurchaseOrder;
import com.vidzai.procurement.entity.ReturnReason;
import com.vidzai.procurement.entity.ReturnResolution;
import com.vidzai.procurement.entity.ReturnStatus;
import com.vidzai.procurement.entity.User;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.GoodsReturnRepository;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.SupplierUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Inspection and returns. After delivery, Procurement inspects the goods and rejects any that are damaged,
 * wrong, poor quality or expired. The supplier accepts the return (replacement or credit note) or disputes it,
 * and Procurement closes it when settled.
 * - Until a return is settled its value is held back from invoicing; a credit note removes it for good.
 * - A PO cannot be closed while it has an open return.
 */
@Service
public class GoodsReturnService {

    private static final Set<PoStatus> INSPECTABLE = Set.of(PoStatus.PARTIALLY_DELIVERED, PoStatus.DELIVERED);

    private final GoodsReturnRepository returnRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final SupplierUserRepository supplierUserRepository;
    private final UserAccessService userAccessService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    public GoodsReturnService(GoodsReturnRepository returnRepository,
                              PurchaseOrderRepository purchaseOrderRepository,
                              SupplierUserRepository supplierUserRepository,
                              UserAccessService userAccessService,
                              NotificationService notificationService,
                              AuditLogService auditLogService) {
        this.returnRepository = returnRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.supplierUserRepository = supplierUserRepository;
        this.userAccessService = userAccessService;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    // ---------- procurement side ----------

    @Transactional(readOnly = true)
    public List<GoodsReturnResponse> forPo(Long userId, Long poId) {
        userAccessService.requireAnyRole(userId, "PROCUREMENT_OFFICER", "FINANCE", "ADMIN");
        findPo(poId);
        return list(poId);
    }

    @Transactional
    public GoodsReturnResponse raise(Long userId, Long poId, ReturnCreate request) {
        User user = userAccessService.requireAnyRole(userId, "PROCUREMENT_OFFICER", "ADMIN");
        PurchaseOrder po = findPo(poId);
        if (!INSPECTABLE.contains(po.getStatus())) {
            throw new InvalidRequestStateException("Goods can be returned only after delivery and before the PO is closed (now "
                    + po.getStatus() + ")");
        }
        PoItem item = po.getItems().stream().filter(i -> i.getId().equals(request.poItemId())).findFirst()
                .orElseThrow(() -> new BadRequestException("This item is not on " + po.getPoNumber()));
        BigDecimal returnable = returnable(item);
        if (request.quantity().compareTo(returnable) > 0) {
            throw new BadRequestException("Only " + returnable.stripTrailingZeros().toPlainString() + " " + item.getUnit()
                    + " of " + item.getItemName() + " can be returned (received and not already returned)");
        }

        GoodsReturn goodsReturn = new GoodsReturn();
        goodsReturn.setReturnNumber(nextNumber());
        goodsReturn.setPurchaseOrder(po);
        goodsReturn.setItem(item);
        goodsReturn.setQuantity(request.quantity());
        goodsReturn.setReason(parse(ReturnReason.class, request.reason(), "reason"));
        goodsReturn.setDetails(blankToNull(request.details()));
        goodsReturn.setRaisedBy(user);
        GoodsReturn saved = returnRepository.save(goodsReturn);

        auditLogService.log("PURCHASE_ORDER", po.getId(), "RETURN_RAISED", userId,
                saved.getReturnNumber() + ": " + qty(saved) + " × " + item.getItemName() + " (" + saved.getReason() + ")");
        notifySupplier(po, "RETURN_REQUESTED", "Return " + saved.getReturnNumber() + " on " + po.getPoNumber(),
                qty(saved) + " " + item.getUnit() + " of " + item.getItemName() + " rejected at inspection ("
                        + label(saved.getReason()) + "). Please accept with a replacement or credit note, or dispute it.");
        return GoodsReturnResponse.from(saved);
    }

    /** Procurement settles an accepted or disputed return (replacement received / credit note noted / dispute decided). */
    @Transactional
    public GoodsReturnResponse close(Long userId, Long returnId, String note) {
        User user = userAccessService.requireAnyRole(userId, "PROCUREMENT_OFFICER", "ADMIN");
        GoodsReturn goodsReturn = returnRepository.findById(returnId)
                .orElseThrow(() -> new ResourceNotFoundException("Return not found"));
        if (goodsReturn.getStatus() != ReturnStatus.ACCEPTED && goodsReturn.getStatus() != ReturnStatus.DISPUTED) {
            throw new InvalidRequestStateException("Return " + goodsReturn.getReturnNumber()
                    + " can be closed after the supplier has answered (now " + goodsReturn.getStatus() + ")");
        }
        goodsReturn.setStatus(ReturnStatus.CLOSED);
        goodsReturn.setClosingNote(blankToNull(note));
        goodsReturn.setClosedBy(user);
        goodsReturn.setClosedAt(LocalDateTime.now());

        PurchaseOrder po = goodsReturn.getPurchaseOrder();
        auditLogService.log("PURCHASE_ORDER", po.getId(), "RETURN_CLOSED", userId,
                goodsReturn.getReturnNumber() + (goodsReturn.getResolution() == null ? " (dispute settled)" : " (" + goodsReturn.getResolution() + ")"));
        notifySupplier(po, "RETURN_CLOSED", "Return " + goodsReturn.getReturnNumber() + " closed",
                "Procurement closed return " + goodsReturn.getReturnNumber() + " on " + po.getPoNumber()
                        + (goodsReturn.getClosingNote() != null ? ": " + goodsReturn.getClosingNote() : "."));
        return GoodsReturnResponse.from(goodsReturn);
    }

    // ---------- supplier side ----------

    @Transactional(readOnly = true)
    public List<GoodsReturnResponse> forSupplierOrder(Long userId, Long poId) {
        PurchaseOrder po = findPo(poId);
        requireOwnSupplier(userId, po);
        return list(poId);
    }

    @Transactional
    public GoodsReturnResponse respond(Long userId, Long returnId, ReturnDecision decision) {
        GoodsReturn goodsReturn = returnRepository.findById(returnId)
                .orElseThrow(() -> new ResourceNotFoundException("Return not found"));
        PurchaseOrder po = goodsReturn.getPurchaseOrder();
        requireOwnSupplier(userId, po);
        if (goodsReturn.getStatus() != ReturnStatus.REQUESTED) {
            throw new InvalidRequestStateException("Return " + goodsReturn.getReturnNumber() + " was already answered");
        }

        String choice = decision.decision().trim().toUpperCase(Locale.ROOT);
        String note = blankToNull(decision.note());
        if ("ACCEPT".equals(choice)) {
            if (decision.resolution() == null || decision.resolution().isBlank()) {
                throw new BadRequestException("Choose replacement or credit note");
            }
            goodsReturn.setResolution(parse(ReturnResolution.class, decision.resolution(), "resolution"));
            goodsReturn.setStatus(ReturnStatus.ACCEPTED);
        } else if ("DISPUTE".equals(choice)) {
            if (note == null) {
                throw new BadRequestException("Explain why you dispute the return");
            }
            goodsReturn.setStatus(ReturnStatus.DISPUTED);
        } else {
            throw new BadRequestException("Decision must be ACCEPT or DISPUTE");
        }
        goodsReturn.setSupplierNote(note);
        goodsReturn.setRespondedAt(LocalDateTime.now());

        auditLogService.log("PURCHASE_ORDER", po.getId(), "RETURN_" + goodsReturn.getStatus(), userId,
                goodsReturn.getReturnNumber() + (goodsReturn.getResolution() != null ? " · " + goodsReturn.getResolution() : "")
                        + (note != null ? " · " + note : ""));
        String what = goodsReturn.getStatus() == ReturnStatus.ACCEPTED
                ? "accepted return " + goodsReturn.getReturnNumber() + " with a "
                        + (goodsReturn.getResolution() == ReturnResolution.REPLACEMENT ? "replacement" : "credit note")
                : "disputed return " + goodsReturn.getReturnNumber() + ": " + note;
        notificationService.notifyRoleAboutPo("PROCUREMENT_OFFICER", "RETURN_" + goodsReturn.getStatus(),
                po.getSupplier().getLegalName() + " answered " + goodsReturn.getReturnNumber(),
                po.getSupplier().getLegalName() + " " + what + ".", po.getId());
        return GoodsReturnResponse.from(goodsReturn);
    }

    // ---------- used by invoices and PO closing ----------

    /** Quantity of this line whose value is held back by returns (see GoodsReturn.holdsValue). */
    @Transactional(readOnly = true)
    public BigDecimal heldQuantity(PoItem item) {
        return returnRepository.findByItem_Id(item.getId()).stream()
                .filter(GoodsReturn::holdsValue)
                .map(GoodsReturn::getQuantity)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Value of the goods kept on a PO, with GST: Σ (received − held by returns) × unit price × (1 + tax %).
     * Used for the invoice limit and for the budget spent when the PO is closed.
     */
    @Transactional(readOnly = true)
    public BigDecimal keptValue(PurchaseOrder po) {
        BigDecimal total = BigDecimal.ZERO;
        for (PoItem item : po.getItems()) {
            BigDecimal received = item.getReceivedQuantity() == null ? BigDecimal.ZERO : item.getReceivedQuantity();
            received = received.subtract(heldQuantity(item)).max(BigDecimal.ZERO);
            BigDecimal tax = item.getTaxPercent() == null ? BigDecimal.ZERO : item.getTaxPercent();
            BigDecimal net = received.multiply(item.getUnitPrice());
            total = total.add(net.add(net.multiply(tax).divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP)));
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    /** Throws if the PO still has an open return. */
    @Transactional(readOnly = true)
    public void requireNoOpenReturns(Long poId) {
        returnRepository.findByPurchaseOrder_IdOrderByCreatedAtDesc(poId).stream()
                .filter(GoodsReturn::isOpen)
                .findFirst()
                .ifPresent(open -> {
                    throw new InvalidRequestStateException("Settle return " + open.getReturnNumber()
                            + " before closing this PO");
                });
    }

    // ---------- helpers ----------

    private BigDecimal returnable(PoItem item) {
        BigDecimal received = item.getReceivedQuantity() == null ? BigDecimal.ZERO : item.getReceivedQuantity();
        return received.subtract(heldQuantity(item)).max(BigDecimal.ZERO);
    }

    private List<GoodsReturnResponse> list(Long poId) {
        return returnRepository.findByPurchaseOrder_IdOrderByCreatedAtDesc(poId).stream()
                .map(GoodsReturnResponse::from).toList();
    }

    private PurchaseOrder findPo(Long poId) {
        return purchaseOrderRepository.findById(poId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found"));
    }

    /** A supplier may only see and answer returns on its own orders (others get 404). */
    private void requireOwnSupplier(Long userId, PurchaseOrder po) {
        userAccessService.requireAnyRole(userId, "SUPPLIER");
        Long own = supplierUserRepository.findByUserId(userId).map(link -> link.getSupplier().getId()).orElse(-1L);
        if (!po.getSupplier().getId().equals(own)) {
            throw new ResourceNotFoundException("Purchase order not found");
        }
    }

    private void notifySupplier(PurchaseOrder po, String type, String title, String message) {
        supplierUserRepository.findBySupplier_Id(po.getSupplier().getId()).forEach(link ->
                notificationService.notifyUserAboutPo(link.getUserId(), type, title, message, po.getId()));
    }

    /** RET-2026-00001, RET-2026-00002, ... */
    private String nextNumber() {
        String prefix = "RET-" + LocalDate.now().getYear() + "-";
        long sequence = returnRepository.countByReturnNumberStartingWith(prefix) + 1;
        return prefix + String.format(Locale.ROOT, "%05d", sequence);
    }

    private <E extends Enum<E>> E parse(Class<E> type, String value, String field) {
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new BadRequestException("Unknown " + field + ": " + value);
        }
    }

    private String qty(GoodsReturn r) {
        return r.getQuantity().stripTrailingZeros().toPlainString();
    }

    private String label(ReturnReason reason) {
        return switch (reason) {
            case DAMAGED -> "damaged";
            case WRONG_ITEM -> "wrong item";
            case QUALITY_ISSUE -> "quality issue";
            case EXPIRED -> "expired";
            case OTHER -> "other";
        };
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
