
package com.panama.controller;

import com.panama.dto.MultiStockRequest;
import com.panama.dto.MultiStockResponse;
import com.panama.service.MultiStockPricingService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/pricing")
public class MultiStockController {

    private final MultiStockPricingService multiStockPricingService;

    public MultiStockController(
            MultiStockPricingService multiStockPricingService) {

        this.multiStockPricingService = multiStockPricingService;
    }

    /**
     * Calculate option prices for multiple stocks.
     *
     * Endpoint:
     * POST /api/pricing/multiple
     */
    @PostMapping("/multiple")
    public ResponseEntity<MultiStockResponse> calculateMultiple(
            @Valid @RequestBody MultiStockRequest request) {

        long startTime = System.nanoTime();

        MultiStockResponse response =
                multiStockPricingService.price(request);

        long executionTime = System.nanoTime() - startTime;

        return ResponseEntity.ok(response);
    }
}

