package com.vidzai.procurement.dto;

import com.vidzai.procurement.entity.ApprovalDelegation;

import java.time.LocalDate;

public record DelegationResponse(
        Long id,
        Long fromUserId,
        String fromUserName,
        Long toUserId,
        String toUserName,
        LocalDate startDate,
        LocalDate endDate,
        String reason,
        boolean active,
        boolean inEffect) {

    public static DelegationResponse from(ApprovalDelegation d) {
        return new DelegationResponse(d.getId(), d.getFromUser().getId(), d.getFromUser().getFullName(),
                d.getToUser().getId(), d.getToUser().getFullName(), d.getStartDate(), d.getEndDate(),
                d.getReason(), d.isActive(), d.coversToday());
    }
}
