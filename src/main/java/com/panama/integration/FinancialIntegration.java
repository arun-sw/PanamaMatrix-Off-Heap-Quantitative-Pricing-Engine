
package com.panama.integration;

import com.panama.dto.PricingRequest;
import com.panama.service.FinancialPricingEngine;

import org.springframework.stereotype.Component;

@Component
public class FinancialIntegration {

    private final FinancialPricingEngine financialPricingEngine;

    public FinancialIntegration(
            FinancialPricingEngine financialPricingEngine) {
        this.financialPricingEngine = financialPricingEngine;
    }

    public double calculateCall(PricingRequest request) {
        validateRequest(request);
        return financialPricingEngine.calculateCall(request);
    }

    public double calculatePut(PricingRequest request) {
        validateRequest(request);
        return financialPricingEngine.calculatePut(request);
    }

    private void validateRequest(PricingRequest request) {
        if (request == null) {
            throw new IllegalArgumentException(
                    "Pricing request cannot be null."
            );
        }
    }
}
