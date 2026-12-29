package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.Rfq;
import com.vidzai.procurement.entity.RfqStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RfqRepository extends JpaRepository<Rfq, Long> {

    List<Rfq> findAllByOrderByCreatedAtDesc();

    boolean existsByRequisition_IdAndStatus(Long requisitionId, RfqStatus status);

    long countByRfqNumberStartingWith(String prefix);
}
