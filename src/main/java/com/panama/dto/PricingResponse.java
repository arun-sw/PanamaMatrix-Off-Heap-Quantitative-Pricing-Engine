
package com.panama.dto;

public record PricingResponse(

        String status,

        String optionType,

        double optionPrice,

        long executionTimeNs

) {
}
