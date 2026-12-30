package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.SupplierUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface SupplierUserRepository extends JpaRepository<SupplierUser, Long> {

    Optional<SupplierUser> findByUserId(Long userId);

    List<SupplierUser> findBySupplier_Id(Long supplierId);

    /** Ids of the suppliers that have at least one portal login. */
    @Query("select distinct su.supplier.id from SupplierUser su")
    List<Long> findSupplierIdsWithLogin();
}
