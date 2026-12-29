
package com.panama.service;

import com.panama.dto.PricingRequest;
import com.panama.dto.PricingResponse;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PricingService {

    private final FinancialPricingEngine pricingEngine;
    private final PricingHistoryService pricingHistoryService;

    public PricingService(
            FinancialPricingEngine pricingEngine,
            PricingHistoryService pricingHistoryService) {

        this.pricingEngine = pricingEngine;
        this.pricingHistoryService = pricingHistoryService;
    }

    /**
     * Calculates a Call Option and saves its pricing history.
     */
    @Transactional
    public PricingResponse calculateCall(
            String symbol,
            String exchange,
            PricingRequest request) {

        validateMetadata(symbol, exchange, request);

        long startTime = System.nanoTime();

        double optionPrice = pricingEngine.calculateCall(request);

        long executionTime = System.nanoTime() - startTime;

        pricingHistoryService.savePricingHistory(
                symbol.trim().toUpperCase(),
                exchange.trim().toUpperCase(),
                "CALL",
                request.stockPrice(),
                request.strikePrice(),
                request.volatility(),
                request.riskFreeRate(),
                request.maturity(),
                optionPrice,
                executionTime
        );

        return new PricingResponse(
                "SUCCESS",
                "CALL",
                optionPrice,
                executionTime
        );
    }

    /**
     * Calculates a Put Option and saves its pricing history.
     */
    @Transactional
    public PricingResponse calculatePut(
            String symbol,
            String exchange,
            PricingRequest request) {

        validateMetadata(symbol, exchange, request);

        long startTime = System.nanoTime();

        double optionPrice = pricingEngine.calculatePut(request);

        long executionTime = System.nanoTime() - startTime;

        pricingHistoryService.savePricingHistory(
                symbol.trim().toUpperCase(),
                exchange.trim().toUpperCase(),
                "PUT",
                request.stockPrice(),
                request.strikePrice(),
                request.volatility(),
                request.riskFreeRate(),
                request.maturity(),
                optionPrice,
                executionTime
        );

        return new PricingResponse(
                "SUCCESS",
                "PUT",
                optionPrice,
                executionTime
        );
    }

    /**
     * Validates stock metadata and pricing request.
     */
    private void validateMetadata(
            String symbol,
            String exchange,
            PricingRequest request) {

        if (symbol == null || symbol.isBlank()) {
            throw new IllegalArgumentException(
                    "Stock symbol is required."
            );
        }

        if (exchange == null || exchange.isBlank()) {
            throw new IllegalArgumentException(
                    "Exchange is required."
            );
        }

        String cleanExchange = exchange.trim().toUpperCase();

        if (!cleanExchange.equals("NSE")
                && !cleanExchange.equals("BSE")
                && !cleanExchange.equals("NASDAQ")) {

            throw new IllegalArgumentException(
                    "Supported exchanges are NSE, BSE and NASDAQ."
            );
        }

        if (request == null) {
            throw new IllegalArgumentException(
                    "Pricing request cannot be null."
            );
        }
    }
}
