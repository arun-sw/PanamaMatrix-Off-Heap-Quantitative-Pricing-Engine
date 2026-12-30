
package com.panama.validation;

import com.panama.dto.PricingRequest;

import java.util.Locale;
import java.util.Set;

public final class PricingValidator {

    private static final Set<String> SUPPORTED_EXCHANGES =
            Set.of("NSE", "BSE", "NASDAQ");

    private static final Set<String> SUPPORTED_OPTION_TYPES =
            Set.of("CALL", "PUT");

    private PricingValidator() {
        throw new UnsupportedOperationException(
                "Utility class cannot be instantiated."
        );
    }

    // Validate complete pricing request.
    public static void validatePricingRequest(PricingRequest request) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Pricing request cannot be null."
            );
        }

        validatePositive(request.stockPrice(), "Stock price");
        validatePositive(request.strikePrice(), "Strike price");

        validateNonNegative(
                request.riskFreeRate(),
                "Risk-free rate"
        );

        validatePositive(
                request.volatility(),
                "Volatility"
        );

        validatePositive(
                request.maturity(),
                "Maturity"
        );
    }

    // Validate stock symbol.
    public static void validateSymbol(String symbol) {

        if (symbol == null || symbol.isBlank()) {
            throw new IllegalArgumentException(
                    "Stock symbol cannot be empty."
            );
        }

        String normalized = symbol.trim().toUpperCase(Locale.ROOT);

        if (!normalized.matches("[A-Z0-9][A-Z0-9._-]{0,19}")) {
            throw new IllegalArgumentException(
                    "Invalid stock symbol: " + symbol
            );
        }
    }

    // Validate exchange.
    public static void validateExchange(String exchange) {

        if (exchange == null || exchange.isBlank()) {
            throw new IllegalArgumentException(
                    "Exchange cannot be empty."
            );
        }

        String normalized = exchange.trim().toUpperCase(Locale.ROOT);

        if (!SUPPORTED_EXCHANGES.contains(normalized)) {
            throw new IllegalArgumentException(
                    "Unsupported exchange: " + exchange
                            + ". Supported exchanges: NSE, BSE, NASDAQ."
            );
        }
    }

    // Validate option type.
    public static void validateOptionType(String optionType) {

        if (optionType == null || optionType.isBlank()) {
            throw new IllegalArgumentException(
                    "Option type cannot be empty."
            );
        }

        String normalized =
                optionType.trim().toUpperCase(Locale.ROOT);

        if (!SUPPORTED_OPTION_TYPES.contains(normalized)) {
            throw new IllegalArgumentException(
                    "Invalid option type: " + optionType
                            + ". Allowed types: CALL, PUT."
            );
        }
    }

    // Validate positive numerical values.
    public static void validatePositive(double value, String fieldName) {

        if (!Double.isFinite(value) || value <= 0) {
            throw new IllegalArgumentException(
                    fieldName + " must be a finite value greater than zero."
            );
        }
    }

    // Validate zero or positive numerical values.
    public static void validateNonNegative(
            double value,
            String fieldName) {

        if (!Double.isFinite(value) || value < 0) {
            throw new IllegalArgumentException(
                    fieldName + " must be a finite non-negative value."
            );
        }
    }

    // Validate stock price.
    public static void validateStockPrice(double stockPrice) {
        validatePositive(stockPrice, "Stock price");
    }

    // Validate strike price.
    public static void validateStrikePrice(double strikePrice) {
        validatePositive(strikePrice, "Strike price");
    }

    // Validate volatility.
    public static void validateVolatility(double volatility) {
        validatePositive(volatility, "Volatility");
    }

    // Validate risk-free rate.
    public static void validateRiskFreeRate(double riskFreeRate) {
        validateNonNegative(riskFreeRate, "Risk-free rate");
    }

    // Validate maturity.
    public static void validateMaturity(double maturity) {
        validatePositive(maturity, "Maturity");
    }

    // Normalize exchange name.
    public static String normalizeExchange(String exchange) {

        validateExchange(exchange);

        return exchange.trim().toUpperCase(Locale.ROOT);
    }

    // Normalize option type.
    public static String normalizeOptionType(String optionType) {

        validateOptionType(optionType);

        return optionType.trim().toUpperCase(Locale.ROOT);
    }

    // Normalize stock symbol.
    public static String normalizeSymbol(String symbol) {

        validateSymbol(symbol);

        return symbol.trim().toUpperCase(Locale.ROOT);
    }
}