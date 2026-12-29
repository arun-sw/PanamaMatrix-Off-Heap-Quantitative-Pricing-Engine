
package com.panama.service;

import com.panama.dto.PricingRequest;

/**
 * Financial Pricing Engine Interface
 *
 * Defines the contract for calculating European Call and Put
 * option prices using a financial pricing model.
 */
public interface FinancialPricingEngine {

    /**
     * Calculates the price of a European Call Option.
     *
     * @param request pricing input containing stock price, strike price,
     *                risk-free rate, volatility, and maturity
     * @return calculated Call Option price
     */
    double calculateCall(PricingRequest request);

    /**
     * Calculates the price of a European Put Option.
     *
     * @param request pricing input containing stock price, strike price,
     *                risk-free rate, volatility, and maturity
     * @return calculated Put Option price
     */
    double calculatePut(PricingRequest request);
}
