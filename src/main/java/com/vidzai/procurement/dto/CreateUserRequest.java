package com.vidzai.procurement.dto;

import java.util.List;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/* Data an ADMIN sends to create a user */
@Getter 
@Setter 
@NoArgsConstructor 
public class CreateUserRequest {

    /** Blank text from the form means "no password given". */
    public void setPassword(String password) {
        this.password = password == null || password.isBlank() ? null : password;
    }

    
    @NotBlank (message = "Employee code can't be empty!")
    @Size (max = 30, message = "Employee code must be at most 30 characters")
    private  String employeeCode;

    @NotBlank (message = "Full Name can't be empty!")
    @Size (max = 120, message = "Full name must be at most 120 characters")
    private String fullName;

    @NotBlank (message = "Email can't be empty!")
    @Email (message = "Email is not valid!")
    @Size (max = 150, message = "Email must be at most 150 characters!")
    private String email;

    // Optional: left empty, the user sets their own password with "Forgot password" (a welcome email says how)
    @Size (min = 8, max = 72, message = "Password must be 8 to 72 characters")
    private String password;

    @NotNull (message = "Department is required!")
    private Long departmentId;

    // Reporting manager - Optional
    private Long managerId;

    @NotEmpty (message = "At least one role is required!")
    private List<String> roles;
}
