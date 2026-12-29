package com.vidzai.procurement.dto;

import java.math.BigDecimal;
import java.util.List;

public record SettingsResponse(
        SelectionWeights weights,
        boolean escalationEnabled,
        BigDecimal reviewRating,
        List<ApprovalRuleSetting> approvalRules) {
}
