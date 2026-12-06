package com.vidzai.procurement.service;

import com.vidzai.procurement.entity.Budget;
import com.vidzai.procurement.repository.BudgetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Department budget checks. available = allocated - committed - consumed. */
@Service
public class BudgetService {

    private final BudgetRepository budgetRepository;

    public BudgetService(BudgetRepository budgetRepository) {
        this.budgetRepository = budgetRepository;
    }

    /** Indian financial year: April 2026 to March 2027 = "2026-27". */
    public String currentFiscalYear() {
        LocalDate today = LocalDate.now();
        int startYear = today.getMonthValue() >= 4 ? today.getYear() : today.getYear() - 1;
        return String.format("%d-%02d", startYear, (startYear + 1) % 100);
    }

    /** Money still available this year; zero if the department has no budget. */
    @Transactional(readOnly = true)
    public BigDecimal available(Long departmentId) {
        return budgetRepository.findByDepartment_IdAndFiscalYear(departmentId, currentFiscalYear())
                .map(Budget::getAvailableAmount)
                .orElse(BigDecimal.ZERO);
    }

    /** Reserves money when a requisition is fully approved. */
    @Transactional
    public void commit(Long departmentId, BigDecimal amount) {
        budgetRepository.findByDepartment_IdAndFiscalYear(departmentId, currentFiscalYear())
                .ifPresent(budget -> budget.setCommittedAmount(budget.getCommittedAmount().add(amount)));
    }

    /**
     * Moves money from "committed" to "consumed" when a PO is CLOSED.
     * releaseCommitted = the requisition's approved total (reserved at approval).
     * addConsumed      = the PO's grand total (what was actually spent, incl. GST).
     * Committed never goes below zero.
     */
    @Transactional
    public void consume(Long departmentId, BigDecimal releaseCommitted, BigDecimal addConsumed) {
        budgetRepository.findByDepartment_IdAndFiscalYear(departmentId, currentFiscalYear())
                .ifPresent(budget -> {
                    BigDecimal committed = budget.getCommittedAmount().subtract(releaseCommitted);
                    budget.setCommittedAmount(committed.signum() < 0 ? BigDecimal.ZERO : committed);
                    budget.setConsumedAmount(budget.getConsumedAmount().add(addConsumed));
                });
    }
}