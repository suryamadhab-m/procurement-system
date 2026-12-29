package com.vidzai.procurement.repository;

import com.vidzai.procurement.entity.ApprovalRule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ApprovalRuleRepository extends JpaRepository<ApprovalRule, Long> {

    /** Active rules in level order: L1, L2, L3. */
    List<ApprovalRule> findByActiveTrueOrderByApprovalLevelAsc();

    List<ApprovalRule> findAllByOrderByApprovalLevelAsc();
}