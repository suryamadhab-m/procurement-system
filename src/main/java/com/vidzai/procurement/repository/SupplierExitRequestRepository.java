package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.ExitRequestStatus;
import com.vidzai.procurement.entity.SupplierExitRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupplierExitRequestRepository extends JpaRepository<SupplierExitRequest, Long> {

    List<SupplierExitRequest> findBySupplier_IdOrderByCreatedAtDesc(Long supplierId);

    List<SupplierExitRequest> findAllByOrderByCreatedAtDesc();

    List<SupplierExitRequest> findByStatusOrderByCreatedAtDesc(ExitRequestStatus status);

    boolean existsBySupplier_IdAndStatus(Long supplierId, ExitRequestStatus status);

    long countByStatus(ExitRequestStatus status);
}
