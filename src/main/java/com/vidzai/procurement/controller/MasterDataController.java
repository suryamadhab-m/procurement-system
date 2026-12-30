package com.vidzai.procurement.controller;

import com.vidzai.procurement.security.CurrentUser;

import com.vidzai.procurement.entity.Category;
import com.vidzai.procurement.entity.Department;
import com.vidzai.procurement.entity.Role;
import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.SupplierStatus;
import com.vidzai.procurement.exception.InvalidStatusException;
import com.vidzai.procurement.repository.CategoryRepository;
import com.vidzai.procurement.repository.DepartmentRepository;
import com.vidzai.procurement.repository.RoleRepository;
import com.vidzai.procurement.repository.SupplierRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Read-only master data endpoints. They exist in Milestone 1 to prove that
 * Hibernate / Spring Data JPA is mapped to the MySQL schema correctly.
 * Full CRUD for suppliers is built in Milestone 2.
 */
@RestController
@RequestMapping("/api/master")
@Tag(name = "Master Data", description = "Roles, departments, categories, suppliers")
public class MasterDataController {

    private final RoleRepository roleRepository;
    private final DepartmentRepository departmentRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;

    public MasterDataController(RoleRepository roleRepository,
                                DepartmentRepository departmentRepository,
                                CategoryRepository categoryRepository,
                                SupplierRepository supplierRepository) {
        this.roleRepository = roleRepository;
        this.departmentRepository = departmentRepository;
        this.categoryRepository = categoryRepository;
        this.supplierRepository = supplierRepository;
    }

    @GetMapping("/roles")
    @Operation(summary = "List user roles")
    public List<Role> roles() {
        return roleRepository.findAll();
    }

    @GetMapping("/departments")
    @Operation(summary = "List departments")
    public List<Department> departments() {
        return departmentRepository.findAll();
    }

    @GetMapping("/categories")
    @Operation(summary = "List procurement categories")
    public List<Category> categories() {
        return categoryRepository.findAll();
    }

    // Staff only (a supplier must not see other suppliers' GST, PAN and contacts); ?status=ACTIVE filters
    @PreAuthorize("hasAnyRole('EMPLOYEE','MANAGER','PROCUREMENT_OFFICER','FINANCE','ADMIN')")
    @GetMapping("/suppliers")
    @Operation(summary = "List suppliers (staff only), optionally only one status, e.g. ?status=ACTIVE")
    public List<Supplier> suppliers(@RequestParam(name = "status", required = false) String status) {
        if (status == null || status.isBlank()) {
            return supplierRepository.findAll();
        }
        SupplierStatus wanted;
        try {
            wanted = SupplierStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new InvalidStatusException("Invalid supplier status: " + status);
        }
        return supplierRepository.findByFilters(wanted, null);
    }
}
