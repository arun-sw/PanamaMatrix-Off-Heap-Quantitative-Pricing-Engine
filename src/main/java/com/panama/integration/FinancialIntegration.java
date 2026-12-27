
package com.panama.integration;

import com.panama.dto.PricingRequest;

public class FinancialIntegration {

    public interface FinancialEngine {

        double calculateCall(PricingRequest request);

        double calculatePut(PricingRequest request);

        double calculateMonteCarlo(PricingRequest request);
    }

    private final FinancialEngine financialEngine;

    public FinancialIntegration(FinancialEngine financialEngine) {
        this.financialEngine = financialEngine;
    }

    public double calculateCall(PricingRequest request) {
        return financialEngine.calculateCall(request);
    }

    public double calculatePut(PricingRequest request) {
        return financialEngine.calculatePut(request);
    }

    public double calculateMonteCarlo(PricingRequest request) {
        return financialEngine.calculateMonteCarlo(request);
    }
}
