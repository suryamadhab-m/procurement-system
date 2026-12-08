//package com.vidzai.procurement.dto;
//
//public class PoTimelineResponse {
//
//}
package com.vidzai.procurement.dto;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Getter
@Setter
public class PoTimelineResponse {

    private String fromStatus;
    private String toStatus;
    private Long changedBy;
    private String remarks;
    private LocalDateTime changedAt;
}