package com.vidzai.procurement.dto;

import java.util.List;

public record SettingsResponse(
        SelectionWeights weights,
        boolean escalationEnabled,
        List<ApprovalRuleSetting> approvalRules) {
}
