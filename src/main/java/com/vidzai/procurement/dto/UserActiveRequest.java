package com.vidzai.procurement.dto;

import jakarta.validation.constraints.NotNull;

/** Body of PATCH /api/admin/users/{id}/active: true to activate, false to deactivate. */
public record UserActiveRequest(@NotNull(message = "Say whether the user is active") Boolean active) {
}
