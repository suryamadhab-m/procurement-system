package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.ExitRequestCreate;
import com.vidzai.procurement.dto.PartnershipResponse;
import com.vidzai.procurement.dto.SupplierExitResponse;
import com.vidzai.procurement.entity.ExitRequestStatus;
import com.vidzai.procurement.entity.PoStatus;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.SupplierExitRequest;
import com.vidzai.procurement.entity.SupplierProduct;
import com.vidzai.procurement.entity.SupplierStatus;
import com.vidzai.procurement.entity.SupplierUser;
import com.vidzai.procurement.exception.BadRequestException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.PurchaseOrderRepository;
import com.vidzai.procurement.repository.SupplierExitRequestRepository;
import com.vidzai.procurement.repository.SupplierProductRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.SupplierUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * A supplier can ask to end its partnership with the company (Milestone 5).
 * Supplier: request (reason + last working date) or withdraw while pending.
 * Admin: approve (supplier becomes INACTIVE, its catalog is switched off) or reject with a note.
 * Approval is refused (409) while the supplier still has open orders.
 */
@Service
public class SupplierExitService {

    /** Orders that are still running: they must be delivered or cancelled before the exit. */
    public static final Set<PoStatus> OPEN_ORDER_STATUSES = EnumSet.of(
            PoStatus.CREATED, PoStatus.SENT, PoStatus.CONFIRMED, PoStatus.PROCESSING,
            PoStatus.DISPATCHED, PoStatus.PARTIALLY_DELIVERED);

    private final SupplierExitRequestRepository exitRepository;
    private final SupplierUserRepository supplierUserRepository;
    private final SupplierRepository supplierRepository;
    private final SupplierProductRepository supplierProductRepository;
    private final PurchaseOrderRepository purchaseOrderRepository;
    private final UserAccessService userAccessService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    public SupplierExitService(SupplierExitRequestRepository exitRepository,
                               SupplierUserRepository supplierUserRepository,
                               SupplierRepository supplierRepository,
                               SupplierProductRepository supplierProductRepository,
                               PurchaseOrderRepository purchaseOrderRepository,
                               UserAccessService userAccessService,
                               NotificationService notificationService,
                               AuditLogService auditLogService) {
        this.exitRepository = exitRepository;
        this.supplierUserRepository = supplierUserRepository;
        this.supplierRepository = supplierRepository;
        this.supplierProductRepository = supplierProductRepository;
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.userAccessService = userAccessService;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    // ---------- supplier side ----------

    @Transactional(readOnly = true)
    public PartnershipResponse partnership(Long userId) {
        Supplier supplier = ownSupplier(userId);
        long openOrders = openOrders(supplier.getId());
        List<SupplierExitResponse> requests = exitRepository
                .findBySupplier_IdOrderByCreatedAtDesc(supplier.getId()).stream()
                .map(request -> SupplierExitResponse.from(request, openOrders))
                .toList();
        boolean canRequest = canRequestExit(supplier)
                && !exitRepository.existsBySupplier_IdAndStatus(supplier.getId(), ExitRequestStatus.PENDING);
        return new PartnershipResponse(supplier.getSupplierCode(), supplier.getLegalName(),
                supplier.getStatus().name(), openOrders, canRequest, requests);
    }

    @Transactional
    public SupplierExitResponse requestExit(Long userId, ExitRequestCreate body) {
        Supplier supplier = ownSupplier(userId);
        if (!canRequestExit(supplier)) {
            throw new InvalidRequestStateException(
                    "A supplier with status " + supplier.getStatus() + " cannot request to end the partnership");
        }
        if (exitRepository.existsBySupplier_IdAndStatus(supplier.getId(), ExitRequestStatus.PENDING)) {
            throw new InvalidRequestStateException("You already have a pending request");
        }

        SupplierExitRequest request = new SupplierExitRequest();
        request.setSupplier(supplier);
        request.setRequestedBy(userId);
        request.setReason(body.reason().trim());
        request.setLastWorkingDate(body.lastWorkingDate());
        SupplierExitRequest saved = exitRepository.save(request);

        auditLogService.log("SUPPLIER", supplier.getId(), "EXIT_REQUESTED", userId,
                "Supplier asked to end the partnership from " + body.lastWorkingDate() + ": " + saved.getReason());
        notificationService.notifyRole("ADMIN", "SUPPLIER_EXIT_REQUESTED", "Supplier wants to end the partnership",
                supplier.getLegalName() + " asked to end the partnership from "
                        + body.lastWorkingDate() + ". Reason: " + saved.getReason(), null);

        return SupplierExitResponse.from(saved, openOrders(supplier.getId()));
    }

    @Transactional
    public SupplierExitResponse withdraw(Long userId, Long requestId) {
        Supplier supplier = ownSupplier(userId);
        SupplierExitRequest request = exitRepository.findById(requestId)
                .filter(found -> found.getSupplier().getId().equals(supplier.getId()))
                .orElseThrow(() -> new ResourceNotFoundException("Request not found"));
        requirePending(request);

        request.setStatus(ExitRequestStatus.WITHDRAWN);
        request.setDecidedAt(LocalDateTime.now());
        auditLogService.log("SUPPLIER", supplier.getId(), "EXIT_WITHDRAWN", userId,
                "Supplier withdrew its exit request");
        return SupplierExitResponse.from(request, openOrders(supplier.getId()));
    }

    // ---------- Admin side ----------

    @Transactional(readOnly = true)
    public List<SupplierExitResponse> list(Long userId, String statusText) {
        userAccessService.requireAnyRole(userId, "ADMIN", "PROCUREMENT_OFFICER");
        List<SupplierExitRequest> requests = statusText == null || statusText.isBlank()
                ? exitRepository.findAllByOrderByCreatedAtDesc()
                : exitRepository.findByStatusOrderByCreatedAtDesc(parseStatus(statusText));
        return requests.stream()
                .map(request -> SupplierExitResponse.from(request, openOrders(request.getSupplier().getId())))
                .toList();
    }

    @Transactional
    public SupplierExitResponse approve(Long userId, Long requestId, String note) {
        userAccessService.requireAnyRole(userId, "ADMIN");
        SupplierExitRequest request = find(requestId);
        requirePending(request);

        Supplier supplier = request.getSupplier();
        long openOrders = openOrders(supplier.getId());
        if (openOrders > 0) {
            throw new InvalidRequestStateException("The supplier still has " + openOrders
                    + " open order(s). They must be delivered or cancelled before the partnership ends.");
        }

        request.setStatus(ExitRequestStatus.APPROVED);
        request.setDecidedBy(userId);
        request.setDecidedAt(LocalDateTime.now());
        request.setDecisionNote(trimToNull(note));

        // Supplier leaves: no more orders, catalog switched off (history stays)
        supplier.setStatus(SupplierStatus.INACTIVE);
        supplierRepository.save(supplier);
        List<SupplierProduct> products = supplierProductRepository.findBySupplier_IdAndActiveTrue(supplier.getId());
        products.forEach(product -> product.setActive(false));
        supplierProductRepository.saveAll(products);

        auditLogService.log("SUPPLIER", supplier.getId(), "EXIT_APPROVED", userId,
                "Partnership ended; supplier set to INACTIVE and " + products.size() + " catalog item(s) switched off");
        notifySupplier(supplier.getId(), "SUPPLIER_EXIT_APPROVED", "Partnership ended",
                "Your request to end the partnership was approved. Thank you for working with us.");
        notificationService.notifyRole("PROCUREMENT_OFFICER", "SUPPLIER_EXIT_APPROVED", "Supplier left",
                supplier.getLegalName() + " is now inactive and will not receive new orders.", null);

        return SupplierExitResponse.from(request, 0);
    }

    @Transactional
    public SupplierExitResponse reject(Long userId, Long requestId, String note) {
        userAccessService.requireAnyRole(userId, "ADMIN");
        if (note == null || note.isBlank()) {
            throw new BadRequestException("Please give a note explaining the rejection");
        }
        SupplierExitRequest request = find(requestId);
        requirePending(request);

        request.setStatus(ExitRequestStatus.REJECTED);
        request.setDecidedBy(userId);
        request.setDecidedAt(LocalDateTime.now());
        request.setDecisionNote(note.trim());

        Supplier supplier = request.getSupplier();
        auditLogService.log("SUPPLIER", supplier.getId(), "EXIT_REJECTED", userId,
                "Exit request rejected: " + note.trim());
        notifySupplier(supplier.getId(), "SUPPLIER_EXIT_REJECTED", "Exit request not approved",
                "Your request to end the partnership was not approved. Note: " + note.trim());

        return SupplierExitResponse.from(request, openOrders(supplier.getId()));
    }

    /** For the Admin menu badge. */
    @Transactional(readOnly = true)
    public long pendingCount() {
        return exitRepository.countByStatus(ExitRequestStatus.PENDING);
    }

    // ---------- helpers ----------

    private boolean canRequestExit(Supplier supplier) {
        return supplier.getStatus() == SupplierStatus.ACTIVE || supplier.getStatus() == SupplierStatus.SUSPENDED;
    }

    private Supplier ownSupplier(Long userId) {
        userAccessService.requireAnyRole(userId, "SUPPLIER");
        SupplierUser link = supplierUserRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier account not found"));
        return link.getSupplier();
    }

    private SupplierExitRequest find(Long requestId) {
        return exitRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found"));
    }

    private void requirePending(SupplierExitRequest request) {
        if (request.getStatus() != ExitRequestStatus.PENDING) {
            throw new InvalidRequestStateException("This request is already " + request.getStatus());
        }
    }

    private long openOrders(Long supplierId) {
        return purchaseOrderRepository.countBySupplier_IdAndStatusIn(supplierId, OPEN_ORDER_STATUSES);
    }

    private void notifySupplier(Long supplierId, String type, String title, String message) {
        supplierUserRepository.findBySupplier_Id(supplierId)
                .forEach(link -> notificationService.notifyUser(link.getUserId(), type, title, message, null));
    }

    private ExitRequestStatus parseStatus(String statusText) {
        try {
            return ExitRequestStatus.valueOf(statusText.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Unknown request status: " + statusText);
        }
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
