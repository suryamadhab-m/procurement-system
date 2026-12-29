package com.vidzai.procurement.dto;

import com.vidzai.procurement.entity.PoMessage;

import java.time.LocalDateTime;

/** mine = written by the person looking; seen = the other side has read it. */
public record PoMessageResponse(
        Long id,
        String senderName,
        boolean fromSupplier,
        boolean mine,
        boolean seen,
        String body,
        LocalDateTime createdAt) {

    public static PoMessageResponse from(PoMessage m, Long viewerId) {
        boolean seen = m.isFromSupplier() ? m.isReadByCompany() : m.isReadBySupplier();
        return new PoMessageResponse(m.getId(), m.getSender().getFullName(), m.isFromSupplier(),
                m.getSender().getId().equals(viewerId), seen, m.getBody(), m.getCreatedAt());
    }
}
