
package com.vidzai.procurement.dto;

import java.util.List;
import java.util.Map;

public record LiveOrdersResponse(
        List<LiveOrderRow> orders,
        Map<String, Long> statusCounts
) {
}
