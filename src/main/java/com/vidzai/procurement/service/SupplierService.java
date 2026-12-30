package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.SupplierRequest;
import com.vidzai.procurement.dto.SupplierResponse;
import com.vidzai.procurement.dto.SupplierStatusRequest;
import com.vidzai.procurement.entity.Category;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.SupplierStatus;
import com.vidzai.procurement.exception.DuplicateResourceException;
import com.vidzai.procurement.exception.ForbiddenActionException;
import com.vidzai.procurement.exception.InvalidRequestStateException;
import com.vidzai.procurement.exception.InvalidStatusException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Supplier management (Module 1).
 * Status flow: PENDING_VERIFICATION -> ACTIVE (Admin approves) or BLACKLISTED (Admin rejects);
 *              ACTIVE -> SUSPENDED (Procurement or Admin); SUSPENDED -> ACTIVE (Admin);
 *              ACTIVE / SUSPENDED -> BLACKLISTED (final); INACTIVE -> ACTIVE (Admin re-onboards).
 * INACTIVE itself is set only by an approved exit request (SupplierExitService).
 * Procurement registers suppliers; only Admin can make a supplier ACTIVE or reject a new one.
 * 400 bad input · 403 wrong role · 404 not found · 409 duplicate GST or status change not allowed.
 */
@Service
public class SupplierService {

    private final SupplierRepository supplierRepository;
    private final CategoryRepository categoryRepository;
    private final UserAccessService userAccessService;
    private final AuditLogService auditLogService;
    private final NotificationService notificationService;
    private final SupplierPortalAccountService portalAccountService;

    public SupplierService(
            SupplierRepository supplierRepository,
            CategoryRepository categoryRepository,
            UserAccessService userAccessService,
            AuditLogService auditLogService,
            NotificationService notificationService,
            SupplierPortalAccountService portalAccountService) {

        this.supplierRepository = supplierRepository;
        this.categoryRepository = categoryRepository;
        this.userAccessService = userAccessService;
        this.auditLogService = auditLogService;
        this.notificationService = notificationService;
        this.portalAccountService = portalAccountService;
    }

    @Transactional
    public SupplierResponse create(SupplierRequest request, Long userId) {

        // Check whether the user has permission
        userAccessService.requireAnyRole(userId, "PROCUREMENT_OFFICER", "ADMIN");

        // Check for duplicate GST number
        if (request.getGstNumber() != null
                && supplierRepository.existsByGstNumber(request.getGstNumber())) {
            throw new DuplicateResourceException(
                    "Supplier with GST number " + request.getGstNumber() + " already exists");
        }

        // Fetch the selected categories
        List<Category> categories = categoryRepository.findAllById(request.getCategoryIds());
        if (categories.size() != request.getCategoryIds().stream().distinct().count()) {
            throw new ResourceNotFoundException("One or more categories do not exist");
        }

        // Create supplier
        Supplier supplier = new Supplier();
        supplier.setSupplierCode("SUP-" + String.format("%04d", supplierRepository.count() + 1));
        supplier.setLegalName(request.getLegalName().trim());
        supplier.setContactPerson(request.getContactPerson());
        supplier.setEmail(request.getEmail().trim());
        supplier.setPhone(request.getPhone());
        supplier.setGstNumber(request.getGstNumber());
        supplier.setPanNumber(request.getPanNumber());
        supplier.setAddressLine(request.getAddressLine());
        supplier.setCity(request.getCity());
        supplier.setState(request.getState());
        supplier.setPaymentTerms(request.getPaymentTerms());
        supplier.setStatus(SupplierStatus.PENDING_VERIFICATION);
        supplier.setRegisteredBy(userId);
        supplier.setCategories(new HashSet<>(categories));

        Supplier savedSupplier = supplierRepository.save(supplier);

        // Record the action
        auditLogService.log("SUPPLIER", savedSupplier.getId(), "CREATE", userId,
                "Supplier registered: " + savedSupplier.getLegalName());

        // A new supplier waits for Admin approval before it can receive orders
        notificationService.notifyRole("ADMIN", "SUPPLIER_APPROVAL_REQUIRED", "New supplier to approve",
                savedSupplier.getLegalName() + " (" + savedSupplier.getSupplierCode()
                        + ") was registered and is waiting for your approval.", null);

        return SupplierResponse.from(savedSupplier);
    }

    @Transactional(readOnly = true)
    public List<SupplierResponse> getAll(String statusText, Long categoryId) {

        SupplierStatus status = null;

        // Convert status text into enum
        if (statusText != null && !statusText.isBlank()) {
            try {
                status = SupplierStatus.valueOf(statusText.trim().toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new InvalidStatusException("Invalid supplier status: " + statusText);
            }
        }

        // Fetch suppliers using optional filters, marking the ones with a portal login
        Set<Long> withLogin = portalAccountService.supplierIdsWithLogin();
        return supplierRepository.findByFilters(status, categoryId)
                .stream()
                .map(supplier -> {
                    SupplierResponse response = SupplierResponse.from(supplier);
                    response.setPortalLogin(withLogin.contains(supplier.getId()));
                    return response;
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public SupplierResponse getById(Long id) {

        Supplier supplier = supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier with ID " + id + " does not exist"));

        SupplierResponse response = SupplierResponse.from(supplier);
        response.setPortalLogin(portalAccountService.hasLogin(supplier.getId()));
        return response;
    }

    @Transactional
    public SupplierResponse update(Long id, SupplierRequest request, Long userId) {

        // Check user permission
        userAccessService.requireAnyRole(userId, "PROCUREMENT_OFFICER", "ADMIN");

        // Find existing supplier
        Supplier supplier = supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier with ID " + id + " does not exist"));

        // Blacklisted suppliers cannot be edited (409 - not allowed in the current state)
        if (supplier.getStatus() == SupplierStatus.BLACKLISTED) {
            throw new InvalidRequestStateException("Blacklisted suppliers cannot be edited");
        }

        // Check duplicate GST number
        if (request.getGstNumber() != null
                && !request.getGstNumber().equals(supplier.getGstNumber())
                && supplierRepository.existsByGstNumber(request.getGstNumber())) {
            throw new DuplicateResourceException("Supplier with this GST number already exists");
        }

        // Fetch categories
        List<Category> categories = categoryRepository.findAllById(request.getCategoryIds());
        if (categories.size() != request.getCategoryIds().stream().distinct().count()) {
            throw new ResourceNotFoundException("One or more categories do not exist");
        }

        // Update supplier details
        String oldEmail = supplier.getEmail();
        supplier.setLegalName(request.getLegalName().trim());
        supplier.setContactPerson(request.getContactPerson());
        supplier.setEmail(request.getEmail().trim());
        supplier.setPhone(request.getPhone());
        supplier.setGstNumber(request.getGstNumber());
        supplier.setPanNumber(request.getPanNumber());
        supplier.setAddressLine(request.getAddressLine());
        supplier.setCity(request.getCity());
        supplier.setState(request.getState());
        supplier.setPaymentTerms(request.getPaymentTerms());
        supplier.setCategories(new HashSet<>(categories));

        // The portal login follows the supplier's email (refused if the new email is another account's)
        portalAccountService.syncLoginEmail(supplier, oldEmail, userId);

        Supplier updatedSupplier = supplierRepository.saveAndFlush(supplier);

        // Record audit log
        auditLogService.log("SUPPLIER", updatedSupplier.getId(), "UPDATE", userId, "Supplier details updated");

        SupplierResponse response = SupplierResponse.from(updatedSupplier);
        response.setPortalLogin(portalAccountService.hasLogin(updatedSupplier.getId()));
        return response;
    }

    @Transactional
    public SupplierResponse changeStatus(Long id, SupplierStatusRequest request, Long userId) {

        // Check user permission
        userAccessService.requireAnyRole(userId, "PROCUREMENT_OFFICER", "ADMIN");

        // Find supplier
        Supplier supplier = supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier with ID " + id + " does not exist"));

        // Convert status text into enum (unknown word -> 400)
        SupplierStatus newStatus;
        try {
            newStatus = SupplierStatus.valueOf(request.getStatus().trim().toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new InvalidStatusException("Invalid supplier status: " + request.getStatus());
        }

        SupplierStatus currentStatus = supplier.getStatus();

        // Check allowed status transitions
        boolean allowed =
                (currentStatus == SupplierStatus.PENDING_VERIFICATION
                        && (newStatus == SupplierStatus.ACTIVE || newStatus == SupplierStatus.BLACKLISTED))
                        || (currentStatus == SupplierStatus.ACTIVE
                        && (newStatus == SupplierStatus.SUSPENDED || newStatus == SupplierStatus.BLACKLISTED))
                        || (currentStatus == SupplierStatus.SUSPENDED
                        && (newStatus == SupplierStatus.ACTIVE || newStatus == SupplierStatus.BLACKLISTED))
                        || (currentStatus == SupplierStatus.INACTIVE && newStatus == SupplierStatus.ACTIVE);

        // Valid status word but not allowed from the current status (409)
        if (!allowed) {
            throw new InvalidRequestStateException(
                    "Cannot change supplier status from " + currentStatus + " to " + newStatus);
        }

        // Only Admin approves suppliers: making one ACTIVE, or rejecting a new registration (403)
        boolean adminDecision = newStatus == SupplierStatus.ACTIVE
                || currentStatus == SupplierStatus.PENDING_VERIFICATION;
        if (adminDecision && !userAccessService.hasRole(userId, "ADMIN")) {
            throw new ForbiddenActionException("Only an Admin can approve, reactivate or reject a supplier");
        }

        // Remarks are required for suspension and blacklisting (400)
        if ((newStatus == SupplierStatus.SUSPENDED || newStatus == SupplierStatus.BLACKLISTED)
                && (request.getRemarks() == null || request.getRemarks().isBlank())) {
            throw new InvalidStatusException("Remarks are required for suspension or blacklisting");
        }

        // Save verification details
        if (currentStatus == SupplierStatus.PENDING_VERIFICATION && newStatus == SupplierStatus.ACTIVE) {
            supplier.setVerifiedBy(userId);
            supplier.setVerifiedAt(LocalDateTime.now());
        }

        supplier.setStatus(newStatus);
        Supplier updatedSupplier = supplierRepository.saveAndFlush(supplier);

        // Record audit log
        auditLogService.log("SUPPLIER", updatedSupplier.getId(), "STATUS_CHANGE", userId,
                "Status changed from " + currentStatus + " to " + newStatus + ". Remarks: " + request.getRemarks());

        if (currentStatus == SupplierStatus.PENDING_VERIFICATION && newStatus == SupplierStatus.ACTIVE) {
            notificationService.notifyRole("PROCUREMENT_OFFICER", "SUPPLIER_APPROVED", "Supplier approved",
                    updatedSupplier.getLegalName() + " was approved by Admin and can now receive orders.", null);
        }

        // An ACTIVE supplier gets its supplier portal login (created once, then left as it is)
        SupplierPortalAccountService.Result portal = null;
        if (newStatus == SupplierStatus.ACTIVE) {
            portal = portalAccountService.ensureLogin(updatedSupplier, userId);
        }

        SupplierResponse response = SupplierResponse.from(updatedSupplier);
        response.setPortalLogin(portalAccountService.hasLogin(updatedSupplier.getId()));
        if (portal != null && portal.outcome() != SupplierPortalAccountService.Outcome.ALREADY_EXISTS) {
            response.setPortalLoginMessage(portal.message());
        }
        return response;
    }
}