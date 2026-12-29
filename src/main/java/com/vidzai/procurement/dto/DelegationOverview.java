package com.vidzai.procurement.dto;

import java.util.List;

/** My delegations (given and received) and the colleagues I can hand my approvals to. */
public record DelegationOverview(
        List<DelegationResponse> given,
        List<DelegationResponse> received,
        List<UserOption> candidates) {

    public record UserOption(Long id, String fullName, String department) {
    }
}
