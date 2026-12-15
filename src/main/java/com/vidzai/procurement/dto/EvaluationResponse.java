package com.vidzai.procurement.dto;

import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;

@Getter
@Setter
public class EvaluationResponse {

    private Long id;
    private Long purchaseOrderId;
    private Integer onTimeScore;
    private Integer qualityScore;
    private Integer priceScore;
    private BigDecimal overallScore;
    private String remarks;
}