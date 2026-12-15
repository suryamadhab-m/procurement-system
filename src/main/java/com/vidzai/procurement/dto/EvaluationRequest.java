
package com.vidzai.procurement.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EvaluationRequest {

    @Min(1)
    @Max(5)
    private Integer onTimeScore;

    @Min(1)
    @Max(5)
    private Integer qualityScore;

    @Min(1)
    @Max(5)
    private Integer priceScore;

    @Size(max = 500)
    private String remarks;
}