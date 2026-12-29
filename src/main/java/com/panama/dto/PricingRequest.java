
package com.panama.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record PricingRequest(

        @NotNull(message = "Stock price is required")
        @DecimalMin(value = "0.0", inclusive = false,
                message = "Stock price must be greater than zero")
        Double stockPrice,

        @NotNull(message = "Strike price is required")
        @DecimalMin(value = "0.0", inclusive = false,
                message = "Strike price must be greater than zero")
        Double strikePrice,

        @NotNull(message = "Risk-free rate is required")
        @DecimalMin(value = "0.0",
                message = "Risk-free rate cannot be negative")
        Double riskFreeRate,

        @NotNull(message = "Volatility is required")
        @DecimalMin(value = "0.0", inclusive = false,
                message = "Volatility must be greater than zero")
        Double volatility,

        @NotNull(message = "Maturity is required")
        @DecimalMin(value = "0.0", inclusive = false,
                message = "Maturity must be greater than zero")
        Double maturity

) {
}
