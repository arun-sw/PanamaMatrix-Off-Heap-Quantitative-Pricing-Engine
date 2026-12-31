
package com.panama.dto;

/**
 * Response DTO for single-stock Black-Scholes option pricing.
 *
 * @param status          Request execution status.
 * @param optionType      CALL or PUT.
 * @param optionPrice     Calculated option price.
 * @param executionTimeNs Execution time in nanoseconds.
 */
public record PricingResponse(

        String status,

        String optionType,

        double optionPrice,

        long executionTimeNs

) {
}

