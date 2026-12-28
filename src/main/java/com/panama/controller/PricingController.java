
package com.panama.controller;

import com.panama.dto.MultiStockRequest;
import com.panama.dto.MultiStockResponse;
import com.panama.dto.PricingRequest;
import com.panama.dto.PricingResponse;
import com.panama.service.FinancialPricingEngine;
import com.panama.service.MultiStockPricingService;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/pricing")
public class PricingController {

    private final FinancialPricingEngine engine;
    private final MultiStockPricingService multiStockPricingService;

    public PricingController(
            FinancialPricingEngine engine,
            MultiStockPricingService multiStockPricingService) {

        this.engine = engine;
        this.multiStockPricingService = multiStockPricingService;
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

    /**
     * Calculate option prices for multiple stocks.
     */
    @PostMapping("/multiple")
    public MultiStockResponse calculateMultiple(
            @RequestBody MultiStockRequest request) {

        return multiStockPricingService.price(request);
    }
}
