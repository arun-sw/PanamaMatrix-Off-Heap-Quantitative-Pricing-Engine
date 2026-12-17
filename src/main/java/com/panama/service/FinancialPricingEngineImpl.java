<<<<<<< HEAD

=======
>>>>>>> e2c5bf3c75f71c65bdf1abe22000bf4f103ec431
package com.panama.service;

import com.panama.dto.PricingRequest;
import org.springframework.stereotype.Service;

@Service
<<<<<<< HEAD
public class FinancialPricingEngineImpl implements FinancialPricingEngine {

    private static final double SQRT_TWO = Math.sqrt(2.0);

    @Override
    public double calculateCall(PricingRequest request) {
        validate(request);

        double s = request.getStockPrice();
        double k = request.getStrikePrice();
        double r = request.getInterestRate();
        double sigma = request.getVolatility();
        double t = request.getTimeToMaturity();

        if (t == 0) {
            return Math.max(s - k, 0.0);
        }

        if (sigma == 0) {
            return Math.max(s - k * Math.exp(-r * t), 0.0);
        }

        double d1 = (Math.log(s / k)
                + (r + 0.5 * sigma * sigma) * t)
                / (sigma * Math.sqrt(t));

        double d2 = d1 - sigma * Math.sqrt(t);

        return s * normalCdf(d1)
                - k * Math.exp(-r * t) * normalCdf(d2);
=======
public class FinancialPricingEngineImpl
        implements FinancialPricingEngine {

    @Override
    public double calculateCall(PricingRequest request) {

        // Temporary integration placeholder.
        // Replace with Person 2's Black-Scholes implementation.

        throw new UnsupportedOperationException(
                "Call option engine is not integrated yet"
        );
>>>>>>> e2c5bf3c75f71c65bdf1abe22000bf4f103ec431
    }

    @Override
    public double calculatePut(PricingRequest request) {
<<<<<<< HEAD
        validate(request);

        double s = request.getStockPrice();
        double k = request.getStrikePrice();
        double r = request.getInterestRate();
        double sigma = request.getVolatility();
        double t = request.getTimeToMaturity();

        if (t == 0) {
            return Math.max(k - s, 0.0);
        }

        if (sigma == 0) {
            return Math.max(k * Math.exp(-r * t) - s, 0.0);
        }

        double d1 = (Math.log(s / k)
                + (r + 0.5 * sigma * sigma) * t)
                / (sigma * Math.sqrt(t));

        double d2 = d1 - sigma * Math.sqrt(t);

        return k * Math.exp(-r * t) * normalCdf(-d2)
                - s * normalCdf(-d1);
    }

    private void validate(PricingRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Request cannot be null");
        }

        if (!Double.isFinite(request.getStockPrice())
                || !Double.isFinite(request.getStrikePrice())
                || !Double.isFinite(request.getInterestRate())
                || !Double.isFinite(request.getVolatility())
                || !Double.isFinite(request.getTimeToMaturity())) {
            throw new IllegalArgumentException(
                    "All pricing inputs must be finite numbers");
        }

        if (request.getStockPrice() <= 0
                || request.getStrikePrice() <= 0) {
            throw new IllegalArgumentException(
                    "Stock price and strike price must be positive");
        }

        if (request.getVolatility() < 0
                || request.getTimeToMaturity() < 0) {
            throw new IllegalArgumentException(
                    "Volatility and maturity cannot be negative");
        }
    }

    private double normalCdf(double x) {
        return 0.5 * (1.0 + erf(x / SQRT_TWO));
    }

    private double erf(double x) {
        double sign = x < 0 ? -1.0 : 1.0;
        x = Math.abs(x);

        double p = 0.3275911;
        double a1 = 0.254829592;
        double a2 = -0.284496736;
        double a3 = 1.421413741;
        double a4 = -1.453152027;
        double a5 = 1.061405429;

        double t = 1.0 / (1.0 + p * x);

        double y = 1.0 - (((((a5 * t + a4) * t)
                + a3) * t + a2) * t + a1) * t
                * Math.exp(-x * x);

        return sign * y;
    }
}
=======

        // Temporary integration placeholder.
        // Replace with Person 2's Black-Scholes implementation.

        throw new UnsupportedOperationException(
                "Put option engine is not integrated yet"
        );
    }
}
>>>>>>> e2c5bf3c75f71c65bdf1abe22000bf4f103ec431
