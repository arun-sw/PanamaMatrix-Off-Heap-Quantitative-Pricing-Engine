package com.panama.service;

import com.panama.dto.PricingRequest;
import org.springframework.stereotype.Service;

@Service
public class FinancialPricingEngineImpl
        implements FinancialPricingEngine {

    @Override
    public double calculateCall(PricingRequest request) {

        // Temporary integration placeholder.
        // Replace with Person 2's Black-Scholes implementation.

        throw new UnsupportedOperationException(
                "Call option engine is not integrated yet"
        );
    }

    @Override
    public double calculatePut(PricingRequest request) {

        // Temporary integration placeholder.
        // Replace with Person 2's Black-Scholes implementation.

        throw new UnsupportedOperationException(
                "Put option engine is not integrated yet"
        );
    }
}