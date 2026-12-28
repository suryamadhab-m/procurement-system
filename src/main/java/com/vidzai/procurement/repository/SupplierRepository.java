package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.Supplier;
import com.vidzai.procurement.entity.SupplierStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {

    boolean existsByGstNumber(String gstNumber);

    /** For the Admin badge: suppliers waiting for approval. */
    long countByStatus(SupplierStatus status);

    @Query("SELECT DISTINCT s FROM Supplier s LEFT JOIN s.categories c " +
            "WHERE (:status IS NULL OR s.status = :status) " +
            "AND (:categoryId IS NULL OR c.id = :categoryId)")
    List<Supplier> findByFilters(
            @Param("status") SupplierStatus status,
            @Param("categoryId") Long categoryId
    );
}