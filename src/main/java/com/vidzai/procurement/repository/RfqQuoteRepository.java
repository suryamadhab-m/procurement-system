package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.QuoteStatus;
import com.vidzai.procurement.entity.RfqQuote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RfqQuoteRepository extends JpaRepository<RfqQuote, Long> {

    List<RfqQuote> findBySupplier_IdOrderByIdDesc(Long supplierId);

    long countBySupplier_IdAndStatus(Long supplierId, QuoteStatus status);
}
