package com.panama.controller;

<<<<<<< HEAD
import com.panama.dto.MultiStockRequest;
import com.panama.dto.MultiStockResponse;
import com.panama.dto.PricingRequest;
import com.panama.dto.PricingResponse;
import com.panama.service.FinancialPricingEngine;
import com.panama.service.MultiStockPricingService;
=======
import com.panama.dto.PricingRequest;
import com.panama.dto.PricingResponse;
import com.panama.service.FinancialPricingEngine;

>>>>>>> e2c5bf3c75f71c65bdf1abe22000bf4f103ec431
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/pricing")
public class PricingController {
<<<<<<< HEAD
    private final FinancialPricingEngine engine;
    private final MultiStockPricingService multiStockPricingService;

    public PricingController(FinancialPricingEngine engine, MultiStockPricingService multiStockPricingService) {
        this.engine = engine;
        this.multiStockPricingService = multiStockPricingService;
    }

    @PostMapping("/call")
    public PricingResponse calculateCall(@RequestBody PricingRequest request) {
        long start = System.nanoTime();
        double price = engine.calculateCall(request);
        return new PricingResponse("SUCCESS", "CALL", price, System.nanoTime() - start);
    }

    @PostMapping("/put")
    public PricingResponse calculatePut(@RequestBody PricingRequest request) {
        long start = System.nanoTime();
        double price = engine.calculatePut(request);
        return new PricingResponse("SUCCESS", "PUT", price, System.nanoTime() - start);
    }

    @PostMapping("/multiple")
    public MultiStockResponse calculateMultiple(@RequestBody MultiStockRequest request) {
        return multiStockPricingService.price(request);
    }
}
=======

    private final FinancialPricingEngine engine;

    public PricingController(FinancialPricingEngine engine) {
        this.engine = engine;
    }

    @PostMapping("/call") //Rest API  testing for postman
    public PricingResponse calculateCall(
            @RequestBody PricingRequest request) {

        long start = System.nanoTime();

        double price = engine.calculateCall(request);

        long executionTime =
                System.nanoTime() - start;

        return new PricingResponse(
                "SUCCESS",
                "CALL",
                price,
                executionTime
        );
    }
}
>>>>>>> e2c5bf3c75f71c65bdf1abe22000bf4f103ec431
