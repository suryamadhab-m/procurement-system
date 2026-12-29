package com.vidzai.procurement.dto;

import com.vidzai.procurement.entity.ApprovalRule;

import java.math.BigDecimal;

/** One approval level as the Admin settings page shows it. */
public record ApprovalRuleSetting(
        Long id,
        int level,
        String approverRole,
        String ruleName,
        BigDecimal minAmount,
        BigDecimal maxAmount,
        int slaHours,
        boolean active) {

    public static ApprovalRuleSetting from(ApprovalRule rule) {
        return new ApprovalRuleSetting(rule.getId(), rule.getApprovalLevel(), rule.getApproverRole().getName(),
                rule.getRuleName(), rule.getMinAmount(), rule.getMaxAmount(), rule.getSlaHours(), rule.isActive());
    }
}
