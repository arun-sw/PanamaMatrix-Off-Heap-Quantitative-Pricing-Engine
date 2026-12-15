package com.panama.integration;

//person 2

//wait for Person 2


import com.panama.dto.PricingRequest;

public class FinancialIntegration {

    // Contract for Person 2's financial module
    public interface FinancialEngine {

        double calculateCall(PricingRequest request);

        double calculatePut(PricingRequest request);

        double calculateMonteCarlo(PricingRequest request);
    }

    private final FinancialEngine financialEngine;

    public FinancialIntegration(FinancialEngine financialEngine) {
        this.financialEngine = financialEngine;
    }

    // Call option calculation
    public double calculateCall(PricingRequest request) {
        return financialEngine.calculateCall(request);
    }

    // Put option calculation
    public double calculatePut(PricingRequest request) {
        return financialEngine.calculatePut(request);
    }

    // Monte Carlo calculation
    public double calculateMonteCarlo(PricingRequest request) {
        return financialEngine.calculateMonteCarlo(request);
    }
}