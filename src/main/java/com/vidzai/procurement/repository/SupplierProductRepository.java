package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.SupplierProduct;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SupplierProductRepository extends JpaRepository<SupplierProduct, Long> {

    List<SupplierProduct> findBySupplier_IdAndActiveTrue(Long supplierId);

    Optional<SupplierProduct> findBySupplier_IdAndItemNameIgnoreCaseAndActiveTrue(Long supplierId, String itemName);
}