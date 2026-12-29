
package com.panama.service;

import com.panama.dto.MultiStockRequest;
import com.panama.dto.MultiStockResponse;
import com.panama.dto.PricingRequest;
import com.panama.dto.StockOptionResult;

import com.panama.integration.Instrument;
import com.panama.integration.MarketDataIntegration;
import com.panama.integration.MarketDataIntegration.Quote;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class MultiStockPricingService {

    private final FinancialPricingEngine pricingEngine;
    private final MarketDataIntegration marketDataIntegration;

    public MultiStockPricingService(
            FinancialPricingEngine pricingEngine,
            MarketDataIntegration marketDataIntegration) {

        this.pricingEngine = pricingEngine;
        this.marketDataIntegration = marketDataIntegration;
    }

    /**
     * Calculates option prices for multiple stocks.
     */
    public MultiStockResponse price(MultiStockRequest request) {

        validateRequest(request);

        long startTime = System.nanoTime();

        String exchange = request.exchange().trim().toUpperCase();
        String optionType = request.optionType().trim().toUpperCase();

        List<StockOptionResult> results = new ArrayList<>();
        List<Instrument> instruments = new ArrayList<>();

        Map<String, Instrument> instrumentMap =
                new LinkedHashMap<>();

        // Create instruments for all requested symbols.
        for (String symbol : request.symbols()) {

            try {
                Instrument instrument =
                        new Instrument(symbol, exchange);

                instruments.add(instrument);
                instrumentMap.put(instrument.key(), instrument);

            } catch (IllegalArgumentException exception) {

                results.add(new StockOptionResult(
                        symbol,
                        exchange,
                        0.0,
                        request.strikePrice(),
                        optionType,
                        0.0,
                        "FAILED",
                        exception.getMessage(),
                        0L
                ));
            }
        }

        Map<String, Quote> quotes = new LinkedHashMap<>();
        String marketDataError = null;

        // Fetch prices in one batch.
        if (!instruments.isEmpty()) {
            try {
                quotes = marketDataIntegration.fetchPrices(instruments);

            } catch (RuntimeException exception) {
                marketDataError = exception.getMessage() == null
                        ? "Market data request failed."
                        : exception.getMessage();
            }
        }

        // Calculate option prices for each stock.
        for (Instrument instrument : instruments) {

            long stockStartTime = System.nanoTime();

            try {

                if (marketDataError != null) {
                    throw new IllegalStateException(marketDataError);
                }

                Quote quote = quotes.get(instrument.key());

                if (quote == null) {
                    throw new IllegalStateException(
                            "Market price unavailable for "
                                    + instrument.key()
                    );
                }

                PricingRequest pricingRequest =
                        new PricingRequest(
                                quote.price(),
                                request.strikePrice(),
                                request.riskFreeRate(),
                                request.volatility(),
                                request.maturity()
                        );

                double optionPrice;

                if ("CALL".equals(optionType)) {
                    optionPrice =
                            pricingEngine.calculateCall(pricingRequest);

                } else {
                    optionPrice =
                            pricingEngine.calculatePut(pricingRequest);
                }

                long executionTime =
                        System.nanoTime() - stockStartTime;

                results.add(new StockOptionResult(
                        instrument.symbol(),
                        instrument.exchange(),
                        quote.price(),
                        request.strikePrice(),
                        optionType,
                        optionPrice,
                        "SUCCESS",
                        "Option price calculated successfully.",
                        executionTime
                ));

            } catch (RuntimeException exception) {

                long executionTime =
                        System.nanoTime() - stockStartTime;

                results.add(new StockOptionResult(
                        instrument.symbol(),
                        instrument.exchange(),
                        0.0,
                        request.strikePrice(),
                        optionType,
                        0.0,
                        "FAILED",
                        exception.getMessage() == null
                                ? "Option pricing failed."
                                : exception.getMessage(),
                        executionTime
                ));
            }
        }

        int totalStocks = results.size();

        int successfulStocks = (int) results.stream()
                .filter(result ->
                        "SUCCESS".equalsIgnoreCase(result.status()))
                .count();

        int failedStocks = totalStocks - successfulStocks;

        String status;

        if (failedStocks == 0) {
            status = "SUCCESS";
        } else if (successfulStocks == 0) {
            status = "FAILED";
        } else {
            status = "PARTIAL_SUCCESS";
        }

        long totalExecutionTime =
                System.nanoTime() - startTime;

        return new MultiStockResponse(
                status,
                "Multi-stock option pricing completed.",
                exchange,
                optionType,
                totalStocks,
                successfulStocks,
                failedStocks,
                totalExecutionTime,
                LocalDateTime.now(),
                results
        );
    }

    /**
     * Validates the multi-stock pricing request.
     */
    private void validateRequest(MultiStockRequest request) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Pricing request cannot be null."
            );
        }

        if (request.symbols() == null
                || request.symbols().isEmpty()) {

            throw new IllegalArgumentException(
                    "At least one stock symbol is required."
            );
        }

        if (request.exchange() == null
                || request.exchange().isBlank()) {

            throw new IllegalArgumentException(
                    "Exchange is required."
            );
        }

        String exchange =
                request.exchange().trim().toUpperCase();

        if (!List.of("NSE", "BSE", "NASDAQ").contains(exchange)) {
            throw new IllegalArgumentException(
                    "Supported exchanges are NSE, BSE and NASDAQ."
            );
        }

        if (request.optionType() == null
                || request.optionType().isBlank()) {

            throw new IllegalArgumentException(
                    "Option type is required."
            );
        }

        String optionType =
                request.optionType().trim().toUpperCase();

        if (!optionType.equals("CALL")
                && !optionType.equals("PUT")) {

            throw new IllegalArgumentException(
                    "Option type must be CALL or PUT."
            );
        }
    }
}
