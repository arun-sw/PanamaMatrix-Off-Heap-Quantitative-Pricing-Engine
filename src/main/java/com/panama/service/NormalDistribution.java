
package com.panama.service;

/**
 * Provides standard normal distribution calculations
 * for the Black-Scholes option pricing model.
 */
public final class NormalDistribution {

    private static final double SQRT_TWO = Math.sqrt(2.0);
    private static final double SQRT_TWO_PI = Math.sqrt(2.0 * Math.PI);

    private NormalDistribution() {
        // Utility class: prevent object creation.
    }

    /**
     * Calculates the standard normal probability density function.
     *
     * @param x input value
     * @return probability density
     */
    public static double pdf(double x) {
        validateInput(x);

        return Math.exp(-0.5 * x * x) / SQRT_TWO_PI;
    }

    /**
     * Calculates the standard normal cumulative distribution function.
     *
     * @param x input value
     * @return cumulative probability between 0 and 1
     */
    public static double cdf(double x) {
        validateInput(x);

        return 0.5 * (1.0 + erf(x / SQRT_TWO));
    }

    /**
     * Approximates the error function using a numerical approximation.
     *
     * @param x input value
     * @return approximate error function value
     */
    public static double erf(double x) {
        validateInput(x);

        double sign = Math.copySign(1.0, x);
        double absoluteX = Math.abs(x);

        double t = 1.0 / (1.0 + 0.3275911 * absoluteX);

        double polynomial =
                (((((1.061405429 * t
                        - 1.453152027) * t
                        + 1.421413741) * t
                        - 0.284496736) * t
                        + 0.254829592) * t);

        double result = 1.0
                - polynomial * Math.exp(-absoluteX * absoluteX);

        return sign * result;
    }

    private static void validateInput(double value) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(
                    "Input must be a finite number."
            );
        }
    }
}
