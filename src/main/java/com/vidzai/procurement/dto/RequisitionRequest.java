package com.vidzai.procurement.dto;

import com.vidzai.procurement.entity.Priority;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class RequisitionRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 200, message = "Title must be at most 200 characters")
    private String title;

    @NotBlank(message = "Justification is required")
    private String justification;

    @NotNull(message = "Category is required")
    private Long categoryId;

    private Priority priority = Priority.MEDIUM;

    @Future(message = "Needed-by date must be in the future")
    private LocalDate neededBy;

    @NotEmpty(message = "At least one requisition item is required")
    @Valid
    private List<@Valid RequisitionItemRequest> items = new ArrayList<>();
}
