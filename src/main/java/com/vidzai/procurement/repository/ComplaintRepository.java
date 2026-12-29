package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.Complaint;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ComplaintRepository extends JpaRepository<Complaint, Long> {

    List<Complaint> findAllByOrderByCreatedAtDesc();

    long countByComplaintNumberStartingWith(String prefix);

    long countBySupplier_Id(Long supplierId);
}
