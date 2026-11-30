package com.vidzai.procurement.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.vidzai.procurement.entity.Role;
import com.vidzai.procurement.entity.User;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter 
@Setter 
@NoArgsConstructor
public class UserResponse {
    private  Long id;
    private String employeeCode;
    private String fullName;
    private String email;
    private String department;
    private String managerName;
    private List<String> roles;

    @JsonProperty ("isActive")
    private boolean active;

    /* Call this inside a @Transactional service method (department and manager are lazy). */
    public static UserResponse from (User u) {
        UserResponse r = new UserResponse();

        r.setId(u.getId());
        r.setEmployeeCode(u.getEmployeeCode());
        r.setFullName(u.getFullName());
        r.setEmail(u.getEmail());
        r.setDepartment(u.getDepartment() != null ? u.getDepartment().getName() : null);
        r.setManagerName(u.getManager() != null ? u.getManager().getFullName() : null);
        r.setRoles(u.getRoles().stream().map(Role::getName).sorted().toList());
        r.setActive(u.isActive());

        return r;
    }
}
