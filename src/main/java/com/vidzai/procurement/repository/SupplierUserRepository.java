package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.SupplierUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SupplierUserRepository extends JpaRepository<SupplierUser, Long> {

    Optional<SupplierUser> findByUserId(Long userId);

    List<SupplierUser> findBySupplier_Id(Long supplierId);
}