package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.SupplierPerformance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface SupplierPerformanceRepository extends JpaRepository<SupplierPerformance, Long> {

    /** True if this PO has already been rated (only one rating per PO). */
    boolean existsByPurchaseOrder_Id(Long purchaseOrderId);

    /** All ratings of one supplier, used to work out the supplier's average rating. */
    List<SupplierPerformance> findBySupplier_Id(Long supplierId);

    @Query("select performance from SupplierPerformance performance "
            + "join fetch performance.supplier supplier "
            + "order by supplier.legalName, performance.evaluatedAt desc")
    List<SupplierPerformance> findAllForReport();
}