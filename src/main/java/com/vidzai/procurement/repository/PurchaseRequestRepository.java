package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.PurchaseRequest;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Database operations for purchase requests.
 * JpaRepository already gives save(), findAll(), findById(), existsById(), deleteById() ...
 * Spring Data JPA creates the implementation automatically.
 */
public interface PurchaseRequestRepository extends JpaRepository<PurchaseRequest, Long> {
}
