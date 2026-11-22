package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.Budget;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BudgetRepository extends JpaRepository<Budget, Long> {

    Optional<Budget> findByDepartment_IdAndFiscalYear(Long departmentId, String fiscalYear);
}