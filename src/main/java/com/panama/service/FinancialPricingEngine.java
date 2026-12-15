package com.panama.service;

import com.panama.dto.PricingRequest;

public interface FinancialPricingEngine {

    double calculateCall(PricingRequest request);

    double calculatePut(PricingRequest request);
}