package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.Invoice;
import com.vidzai.procurement.entity.InvoiceStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    List<Invoice> findAllByOrderByCreatedAtDesc();

    List<Invoice> findByStatusOrderByCreatedAtDesc(InvoiceStatus status);

    List<Invoice> findBySupplier_IdOrderByCreatedAtDesc(Long supplierId);

    List<Invoice> findByPurchaseOrder_Id(Long poId);

    boolean existsBySupplier_IdAndInvoiceNumberIgnoreCase(Long supplierId, String invoiceNumber);

    long countByStatusIn(Collection<InvoiceStatus> statuses);
}
