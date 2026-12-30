
package com.panama.controller;

import com.panama.dto.PricingRequest;
import com.panama.dto.PricingResponse;
import com.panama.service.FinancialPricingEngine;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/pricing")
public class PricingController {

    private final FinancialPricingEngine engine;

    public PricingController(FinancialPricingEngine engine) {
        this.engine = engine;
    }

    /**
     * Calculate CALL option price.
     */
    @PostMapping("/call")
    public PricingResponse calculateCall(
            @RequestBody PricingRequest request) {

        long start = System.nanoTime();

        double price = engine.calculateCall(request);

        long executionTime = System.nanoTime() - start;

        return new PricingResponse(
                "SUCCESS",
                "CALL",
                price,
                executionTime
        );
    }

    /**
     * Calculate PUT option price.
     */
    @PostMapping("/put")
    public PricingResponse calculatePut(
            @RequestBody PricingRequest request) {

        long start = System.nanoTime();

        double price = engine.calculatePut(request);

        long executionTime = System.nanoTime() - start;

        return new PricingResponse(
                "SUCCESS",
                "PUT",
                price,
                executionTime
        );
    }
}

