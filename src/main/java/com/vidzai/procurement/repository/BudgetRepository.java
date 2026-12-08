package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.Budget;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BudgetRepository extends JpaRepository<Budget, Long> {

    Optional<Budget> findByDepartment_IdAndFiscalYear(Long departmentId, String fiscalYear);

    @EntityGraph(attributePaths = "department")
    List<Budget> findAllByFiscalYearOrderByDepartment_Code(String fiscalYear);
}