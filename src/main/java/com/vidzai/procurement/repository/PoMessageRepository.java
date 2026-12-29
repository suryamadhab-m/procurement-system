package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.PoMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PoMessageRepository extends JpaRepository<PoMessage, Long> {

    List<PoMessage> findByPurchaseOrder_IdOrderByCreatedAtAscIdAsc(Long poId);

    /** Supplier messages the company has not read yet (badge for Procurement/Admin). */
    long countByFromSupplierTrueAndReadByCompanyFalse();

    /** Company messages a supplier has not read yet (badge in the supplier portal). */
    long countByPurchaseOrder_Supplier_IdAndFromSupplierFalseAndReadBySupplierFalse(Long supplierId);
}
