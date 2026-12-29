
package com.panama.service;

import com.panama.dto.PricingRequest;

import org.springframework.stereotype.Service;

@Service
public class BlackScholesService {

    /**
     * Calculate European CALL option price.
     */
    public double calculateCall(PricingRequest request) {

        double s = request.stockPrice();
        double k = request.strikePrice();
        double r = request.riskFreeRate();
        double sigma = request.volatility();
        double t = request.maturity();

        double d1 = calculateD1(s, k, r, sigma, t);
        double d2 = calculateD2(d1, sigma, t);

        double callPrice =
                s * normalCDF(d1)
                        - k * Math.exp(-r * t) * normalCDF(d2);

        return validateResult(callPrice);
    }

    /**
     * Calculate European PUT option price.
     */
    public double calculatePut(PricingRequest request) {

        double s = request.stockPrice();
        double k = request.strikePrice();
        double r = request.riskFreeRate();
        double sigma = request.volatility();
        double t = request.maturity();

        double d1 = calculateD1(s, k, r, sigma, t);
        double d2 = calculateD2(d1, sigma, t);

        double putPrice =
                k * Math.exp(-r * t) * normalCDF(-d2)
                        - s * normalCDF(-d1);

        return validateResult(putPrice);
    }

    /**
     * Calculate d1.
     */
    private double calculateD1(
            double s,
            double k,
            double r,
            double sigma,
            double t) {

        double numerator =
                Math.log(s / k)
                        + (r + (sigma * sigma) / 2.0) * t;

        double denominator = sigma * Math.sqrt(t);

        return numerator / denominator;
    }

    /**
     * Calculate d2.
     */
    private double calculateD2(
            double d1,
            double sigma,
            double t) {

        return d1 - sigma * Math.sqrt(t);
    }

    /**
     * Standard normal cumulative distribution function.
     *
     * Uses an approximation to the error function.
     */
    private double normalCDF(double x) {

        return 0.5 * (1.0 + erf(x / Math.sqrt(2.0)));
    }

    /**
     * Approximation of the error function.
     */
    private double erf(double x) {

        double sign = x < 0 ? -1.0 : 1.0;
        double value = Math.abs(x);

        double t = 1.0 / (1.0 + 0.3275911 * value);

        double polynomial =
                (((((1.061405429 * t
                        - 1.453152027) * t
                        + 1.421413741) * t
                        - 0.284496736) * t
                        + 0.254829592) * t);

        double result =
                1.0 - polynomial * Math.exp(-value * value);

        return sign * result;
    }

    /**
     * Ensure calculated option price is valid.
     */
    private double validateResult(double price) {

        if (!Double.isFinite(price)) {
            throw new ArithmeticException(
                    "Black-Scholes calculation produced an invalid result."
            );
        }

        return Math.max(0.0, price);
    }
}
