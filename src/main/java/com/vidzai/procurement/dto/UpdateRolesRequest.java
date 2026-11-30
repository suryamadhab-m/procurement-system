package com.vidzai.procurement.dto;

import java.util.List;

import jakarta.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/* Body of PUT/api/admin/users/{id}/roles. */
@Getter 
@Setter 
@NoArgsConstructor 
public class UpdateRolesRequest {
    @NotEmpty (message = "At least one role is required!")
    private List<String> roles;
}
