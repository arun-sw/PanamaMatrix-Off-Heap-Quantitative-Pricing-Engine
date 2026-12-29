
package com.panama.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.util.List;

public record MultiStockRequest(

        @NotEmpty(message = "At least one stock is required")
        @Size(max = 50, message = "Maximum 50 stocks allowed per request")
        List<@NotBlank String> symbols,

        @NotBlank(message = "Exchange is required")
        String exchange,

        @NotBlank(message = "Option type is required")
        String optionType,

        @NotNull(message = "Strike price is required")
        @DecimalMin(value = "0.0", inclusive = false)
        Double strikePrice,

        @NotNull(message = "Risk-free rate is required")
        @DecimalMin("0.0")
        Double riskFreeRate,

        @NotNull(message = "Volatility is required")
        @DecimalMin(value = "0.0", inclusive = false)
        Double volatility,

        @NotNull(message = "Maturity is required")
        @DecimalMin(value = "0.0", inclusive = false)
        Double maturity

) {
}
