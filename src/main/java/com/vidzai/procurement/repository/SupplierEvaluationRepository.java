package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.SupplierEvaluation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupplierEvaluationRepository
        extends JpaRepository<SupplierEvaluation, Long> {

    boolean existsByPurchaseOrder_Id(Long purchaseOrderId);

    List<SupplierEvaluation> findBySupplier_Id(Long supplierId);
}