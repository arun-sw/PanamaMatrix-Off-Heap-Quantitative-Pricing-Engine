
package com.panama.service;

import com.panama.dto.PricingRequest;

import org.springframework.stereotype.Service;

@Service
public class FinancialPricingEngineImpl implements FinancialPricingEngine {

    private final BlackScholesService blackScholesService;

    public FinancialPricingEngineImpl(
            BlackScholesService blackScholesService) {

        this.blackScholesService = blackScholesService;
    }

    /**
     * Calculate European CALL option price.
     */
    @Override
    public double calculateCall(PricingRequest request) {

        validateRequest(request);

        return blackScholesService.calculateCall(request);
    }

    /**
     * Calculate European PUT option price.
     */
    @Override
    public double calculatePut(PricingRequest request) {

        validateRequest(request);

        return blackScholesService.calculatePut(request);
    }

    /**
     * Validate common Black-Scholes inputs.
     */
    private void validateRequest(PricingRequest request) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Pricing request cannot be null."
            );
        }

        validatePositive(request.stockPrice(), "Stock price");
        validatePositive(request.strikePrice(), "Strike price");
        validatePositive(request.volatility(), "Volatility");
        validatePositive(request.maturity(), "Maturity");

        if (request.riskFreeRate() == null
                || !Double.isFinite(request.riskFreeRate())
                || request.riskFreeRate() < 0) {

            throw new IllegalArgumentException(
                    "Risk-free rate must be finite and non-negative."
            );
        }
    }

    private void validatePositive(Double value, String fieldName) {

        if (value == null
                || !Double.isFinite(value)
                || value <= 0) {

            throw new IllegalArgumentException(
                    fieldName + " must be a finite positive number."
            );
        }
    }
}
