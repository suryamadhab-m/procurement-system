package com.vidzai.procurement.service;

import com.vidzai.procurement.dto.CatalogItemResponse;
import com.vidzai.procurement.repository.*;
import java.util.stream.Collectors;
import com.vidzai.procurement.dto.SupplierCatalogUpdateRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.vidzai.procurement.exception.*;
import com.vidzai.procurement.entity.*;
import java.util.List;
import com.vidzai.procurement.dto.CatalogItemRequest;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.Category;
import com.vidzai.procurement.entity.SupplierProduct;
import com.vidzai.procurement.exception.ResourceNotFoundException;
import com.vidzai.procurement.repository.SupplierProductRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import com.vidzai.procurement.repository.CategoryRepository;


@Service
public class SupplierCatalogService {

    private final SupplierProductRepository supplierProductRepository;
    private final SupplierRepository supplierRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierUserRepository supplierUserRepository;
    private final UserAccessService userAccessService;

    public SupplierCatalogService(
            SupplierProductRepository supplierProductRepository,
            SupplierRepository supplierRepository,
            CategoryRepository categoryRepository,
            SupplierUserRepository supplierUserRepository,
            UserAccessService userAccessService) {

        this.supplierProductRepository = supplierProductRepository;
        this.supplierRepository = supplierRepository;
        this.categoryRepository = categoryRepository;
        this.supplierUserRepository = supplierUserRepository;
        this.userAccessService = userAccessService;
    }
    @Transactional(readOnly = true)
    public List<CatalogItemResponse> getCatalog(
            Long userId,
            Long categoryId,
            Long supplierId) {
        var user = userAccessService.requireUser(userId);

        if (user.hasRole("SUPPLIER")) {
            throw new ForbiddenActionException(
                    "Suppliers cannot access the staff catalog"
            );
        }

        return supplierProductRepository.findAll()
                .stream()
                .filter(product ->
                        categoryId == null ||
                                product.getCategory().getId().equals(categoryId))
                .filter(product ->
                        supplierId == null ||
                                product.getSupplier().getId().equals(supplierId))
                .map(CatalogItemResponse::from)
                .collect(Collectors.toList());
    }
    @Transactional(readOnly = true)
    public List<String> getDistinctCatalogItemNames(Long categoryId) {

        return supplierProductRepository.findAll()
                .stream()
                .filter(SupplierProduct::isActive)
                .filter(product ->
                        categoryId == null ||
                                product.getCategory().getId().equals(categoryId))
                .map(SupplierProduct::getItemName)
                .distinct()
                .sorted()
                .toList();
    }
    @Transactional
    public CatalogItemResponse createCatalogItem(
            Long userId,
            CatalogItemRequest request) {

        userAccessService.requireAnyRole(
                userId, "PROCUREMENT_OFFICER", "ADMIN");

        Supplier supplier = supplierRepository.findById(request.getSupplierId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Supplier not found"));

        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Category not found"));

        SupplierProduct product = new SupplierProduct();

        product.setSupplier(supplier);
        product.setCategory(category);
        product.setItemName(request.getItemName());
        product.setUnit(request.getUnit());
        product.setUnitPrice(request.getUnitPrice());
        product.setAvailableQty(request.getAvailableQty());
        product.setLeadTimeDays(request.getLeadTimeDays());
        product.setActive(request.getActive() == null || request.getActive());

        SupplierProduct saved = supplierProductRepository.save(product);

        return CatalogItemResponse.from(saved);
    }
    @Transactional
    public CatalogItemResponse updateCatalogItem(
            Long userId,
            Long productId,
            CatalogItemRequest request) {

        userAccessService.requireAnyRole(
                userId, "PROCUREMENT_OFFICER", "ADMIN");

        SupplierProduct product = supplierProductRepository.findById(productId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Catalog item not found"));

        Supplier supplier = supplierRepository.findById(request.getSupplierId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Supplier not found"));

        Category category = categoryRepository.findById(request.getCategoryId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Category not found"));

        product.setSupplier(supplier);
        product.setCategory(category);
        product.setItemName(request.getItemName());
        product.setUnit(request.getUnit());
        product.setUnitPrice(request.getUnitPrice());
        product.setAvailableQty(request.getAvailableQty());
        product.setLeadTimeDays(request.getLeadTimeDays());

        if (request.getActive() != null) {
            product.setActive(request.getActive());
        }

        SupplierProduct updated = supplierProductRepository.save(product);

        return CatalogItemResponse.from(updated);
    }
    @Transactional(readOnly = true)
    public List<CatalogItemResponse> getSupplierPortalCatalog(Long userId) {
        userAccessService.requireAnyRole(userId, "SUPPLIER");

        SupplierUser supplierUser = supplierUserRepository.findByUserId(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Supplier account not found"));

        Long supplierId = supplierUser.getSupplier().getId();

        return supplierProductRepository.findBySupplier_IdAndActiveTrue(supplierId)
                .stream()
                .map(CatalogItemResponse::from)
                .toList();
    }
    @Transactional
    public CatalogItemResponse updateSupplierCatalogItem(
            Long userId,
            Long productId,
            SupplierCatalogUpdateRequest request) {
        userAccessService.requireAnyRole(userId, "SUPPLIER");

        SupplierUser supplierUser = supplierUserRepository.findByUserId(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Supplier account not found"));

        Long supplierId = supplierUser.getSupplier().getId();

        SupplierProduct product = supplierProductRepository.findById(productId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Catalog item not found"));

        // Suppliers can update only their own catalog items.
        // Return 404 if the item belongs to another supplier.
        if (!product.getSupplier().getId().equals(supplierId)) {
            throw new ResourceNotFoundException("Catalog item not found");
        }

        product.setUnitPrice(request.getUnitPrice());
        product.setAvailableQty(request.getAvailableQty());
        product.setLeadTimeDays(request.getLeadTimeDays());

        SupplierProduct updated = supplierProductRepository.save(product);

        return CatalogItemResponse.from(updated);
    }
}
