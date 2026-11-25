
package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.SupplierRequest;
import com.vidzai.procurement.dto.SupplierResponse;
import com.vidzai.procurement.dto.SupplierStatusRequest;
import com.vidzai.procurement.entity.Category;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.SupplierStatus;
import com.vidzai.procurement.exception.DuplicateResourceException;
import com.vidzai.procurement.exception.InvalidStatusException;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
public class SupplierService {

    private final SupplierRepository supplierRepository;
    private final CategoryRepository categoryRepository;
    private final UserAccessService userAccessService;
    private final AuditLogService auditLogService;

    public SupplierService(
            SupplierRepository supplierRepository,
            CategoryRepository categoryRepository,
            UserAccessService userAccessService,
            AuditLogService auditLogService) {

        this.supplierRepository = supplierRepository;
        this.categoryRepository = categoryRepository;
        this.userAccessService = userAccessService;
        this.auditLogService = auditLogService;
    }
    @Transactional
    public SupplierResponse create(SupplierRequest request, Long userId) {

        // Check whether the user has permission
        userAccessService.requireAnyRole(
                userId, "PROCUREMENT_OFFICER", "ADMIN"
        );

        // Check for duplicate GST number
        if (request.getGstNumber() != null &&
                supplierRepository.existsByGstNumber(request.getGstNumber())) {

            throw new DuplicateResourceException(
                    "Supplier with GST number " + request.getGstNumber() + " already exists"
            );
        }

        // Fetch the selected categories
        List<Category> categories =
                categoryRepository.findAllById(request.getCategoryIds());

        if (categories.size() != request.getCategoryIds().stream().distinct().count()) {
            throw new ResourceNotFoundException("One or more categories do not exist");
        }

        // Create supplier
        Supplier supplier = new Supplier();

        supplier.setSupplierCode(
                "SUP-" + String.format("%04d", supplierRepository.count() + 1)
        );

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
        supplier.setCategories(new java.util.HashSet<>(categories));

        Supplier savedSupplier = supplierRepository.save(supplier);

        // Record the action
        auditLogService.log(
                "SUPPLIER",
                savedSupplier.getId(),
                "CREATE",
                userId,
                "Supplier registered: " + savedSupplier.getLegalName()
        );

        return SupplierResponse.from(savedSupplier);
    }
    @Transactional(readOnly = true)
    public List<SupplierResponse> getAll(String statusText, Long categoryId) {

        SupplierStatus status = null;

        // Convert status text into enum
        if (statusText != null && !statusText.isBlank()) {
            try {
                status = SupplierStatus.valueOf(
                        statusText.trim().toUpperCase()
                );
            } catch (IllegalArgumentException e) {
                throw new InvalidStatusException(
                        "Invalid supplier status: " + statusText
                );
            }
        }

        // Fetch suppliers using optional filters
        return supplierRepository.findByFilters(status, categoryId)
                .stream()
                .map(SupplierResponse::from)
                .toList();
    }
    @Transactional(readOnly = true)
    public SupplierResponse getById(Long id) {

        Supplier supplier = supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Supplier with ID " + id + " does not exist"
                ));

        return SupplierResponse.from(supplier);
    }
    @Transactional
    public SupplierResponse update(Long id, SupplierRequest request, Long userId) {

        // Check user permission
        userAccessService.requireAnyRole(
                userId, "PROCUREMENT_OFFICER", "ADMIN"
        );

        // Find existing supplier
        Supplier supplier = supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Supplier with ID " + id + " does not exist"
                ));

        // Blacklisted suppliers cannot be edited
        if (supplier.getStatus() == SupplierStatus.BLACKLISTED) {
            throw new InvalidStatusException(
                    "Blacklisted suppliers cannot be edited"
            );
        }

        // Check duplicate GST number
        if (request.getGstNumber() != null
                && !request.getGstNumber().equals(supplier.getGstNumber())
                && supplierRepository.existsByGstNumber(request.getGstNumber())) {

            throw new DuplicateResourceException(
                    "Supplier with this GST number already exists"
            );
        }

        // Fetch categories
        List<Category> categories =
                categoryRepository.findAllById(request.getCategoryIds());

        if (categories.size() != request.getCategoryIds().stream().distinct().count()) {
            throw new ResourceNotFoundException(
                    "One or more categories do not exist"
            );
        }

        // Update supplier details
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
        supplier.setCategories(new java.util.HashSet<>(categories));

        Supplier updatedSupplier = supplierRepository.saveAndFlush(supplier);

        // Record audit log
        auditLogService.log(
                "SUPPLIER",
                updatedSupplier.getId(),
                "UPDATE",
                userId,
                "Supplier details updated"
        );

        return SupplierResponse.from(updatedSupplier);
    }
    @Transactional
    public SupplierResponse changeStatus(
            Long id, SupplierStatusRequest request, Long userId) {

        // Check user permission
        userAccessService.requireAnyRole(
                userId, "PROCUREMENT_OFFICER", "ADMIN"
        );

        // Find supplier
        Supplier supplier = supplierRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Supplier with ID " + id + " does not exist"
                ));

        // Convert status text into enum
        SupplierStatus newStatus;

        try {
            newStatus = SupplierStatus.valueOf(
                    request.getStatus().trim().toUpperCase()
            );
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new InvalidStatusException(
                    "Invalid supplier status: " + request.getStatus()
            );
        }

        SupplierStatus currentStatus = supplier.getStatus();

        // Check allowed status transitions
        boolean allowed =
                (currentStatus == SupplierStatus.PENDING_VERIFICATION
                        && (newStatus == SupplierStatus.ACTIVE
                        || newStatus == SupplierStatus.BLACKLISTED))

                        || (currentStatus == SupplierStatus.ACTIVE
                        && (newStatus == SupplierStatus.SUSPENDED
                        || newStatus == SupplierStatus.BLACKLISTED))

                        || (currentStatus == SupplierStatus.SUSPENDED
                        && (newStatus == SupplierStatus.ACTIVE
                        || newStatus == SupplierStatus.BLACKLISTED));

        if (!allowed) {
            throw new InvalidStatusException(
                    "Cannot change supplier status from "
                            + currentStatus + " to " + newStatus
            );
        }

        // Remarks are required for suspension and blacklisting
        if ((newStatus == SupplierStatus.SUSPENDED
                || newStatus == SupplierStatus.BLACKLISTED)
                && (request.getRemarks() == null
                || request.getRemarks().isBlank())) {

            throw new InvalidStatusException(
                    "Remarks are required for suspension or blacklisting"
            );
        }

        // Save verification details
        if (currentStatus == SupplierStatus.PENDING_VERIFICATION
                && newStatus == SupplierStatus.ACTIVE) {

            supplier.setVerifiedBy(userId);
            supplier.setVerifiedAt(LocalDateTime.now());
        }

        supplier.setStatus(newStatus);

        Supplier updatedSupplier = supplierRepository.saveAndFlush(supplier);

        // Record audit log
        auditLogService.log(
                "SUPPLIER",
                updatedSupplier.getId(),
                "STATUS_CHANGE",
                userId,
                "Status changed from " + currentStatus + " to "
                        + newStatus + ". Remarks: " + request.getRemarks()
        );

        return SupplierResponse.from(updatedSupplier);
    }
}
