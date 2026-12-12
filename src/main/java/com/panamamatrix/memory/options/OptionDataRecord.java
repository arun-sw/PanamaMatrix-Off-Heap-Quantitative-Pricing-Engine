package com.panamamatrix.memory.options;

import java.util.Objects;

/**
 * Immutable snapshot of numerical option contract parameters, option price, and Greeks stored
 * off-heap inside {@link OptionsDataOffHeapStore}.
 *
 * @param optionType      {@link OptionType#CALL} or {@link OptionType#PUT}
 * @param underlyingPrice spot price of the underlying equity, finite and &gt;= 0
 * @param strikePrice     option strike price, finite and &gt;= 0
 * @param volatility      annualized implied/model volatility, finite and &gt;= 0
 * @param riskFreeRate    continuously compounded risk-free rate, finite
 * @param timeToMaturity  time to expiration in years, finite and &gt;= 0
 * @param optionPrice     calculated option price, finite and &gt;= 0
 * @param delta           first-order spot sensitivity, finite
 * @param gamma           second-order spot sensitivity, finite
 * @param vega            volatility sensitivity, finite
 * @param theta           time-decay sensitivity, finite
 * @param rho             interest-rate sensitivity, finite
 */
public record OptionDataRecord(
        OptionType optionType,
        double underlyingPrice,
        double strikePrice,
        double volatility,
        double riskFreeRate,
        double timeToMaturity,
        double optionPrice,
        double delta,
        double gamma,
        double vega,
        double theta,
        double rho) {

    public OptionDataRecord {
        Objects.requireNonNull(optionType, "OptionType must not be null");
        validateInputs(underlyingPrice, strikePrice, volatility, riskFreeRate, timeToMaturity);
        validateOutputs(optionPrice, delta, gamma, vega, theta, rho);
    }

    /**
     * Creates an option record with contract inputs populated and pricing/Greeks initialized to
     * {@code 0.0} prior to evaluation by pricing modules.
     */
    public static OptionDataRecord unpriced(
            OptionType optionType,
            double underlyingPrice,
            double strikePrice,
            double volatility,
            double riskFreeRate,
            double timeToMaturity) {
        return new OptionDataRecord(
                optionType,
                underlyingPrice,
                strikePrice,
                volatility,
                riskFreeRate,
                timeToMaturity,
                0.0,
                0.0,
                0.0,
                0.0,
                0.0,
                0.0);
    }

    static void validateInputs(
            double underlyingPrice,
            double strikePrice,
            double volatility,
            double riskFreeRate,
            double timeToMaturity) {
        validateNonNegativeFinite(underlyingPrice, "Underlying price");
        validateNonNegativeFinite(strikePrice, "Strike price");
        validateNonNegativeFinite(volatility, "Volatility");
        validateFinite(riskFreeRate, "Risk-free interest rate");
        validateNonNegativeFinite(timeToMaturity, "Time to maturity");
    }

    static void validateOutputs(
            double optionPrice,
            double delta,
            double gamma,
            double vega,
            double theta,
            double rho) {
        validateNonNegativeFinite(optionPrice, "Option price");
        validateFinite(delta, "Delta");
        validateFinite(gamma, "Gamma");
        validateFinite(vega, "Vega");
        validateFinite(theta, "Theta");
        validateFinite(rho, "Rho");
    }

    static void validateNonNegativeFinite(double value, String label) {
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException(label + " must be finite and >= 0, got: " + value);
        }
    }

    static void validateFinite(double value, String label) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(label + " must be finite, got: " + value);
        }
    }
}
