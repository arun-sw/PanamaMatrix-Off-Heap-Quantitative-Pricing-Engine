package com.panama.service;

import com.panama.dto.PricingRequest;

import com.panama.dto.PricingRequest;
import org.springframework.stereotype.Service;

@Service
public class PricingService {

    private final FinancialPricingEngine engine;

    public PricingService(FinancialPricingEngine engine) {
        this.engine = engine;
    }

    public double calculateCall(PricingRequest request) {
        return engine.calculateCall(request);
    }

    public double calculatePut(PricingRequest request) {
        return engine.calculatePut(request);
    }
}