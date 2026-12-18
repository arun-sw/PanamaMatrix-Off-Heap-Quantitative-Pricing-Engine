
package com.panama.service;

import com.panama.dto.MultiStockRequest;
import com.panama.dto.MultiStockResponse;
import com.panama.dto.PricingRequest;
import com.panama.dto.StockOptionResult;
import com.panama.integration.MarketDataIntegration;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;

@Service
public class MultiStockPricingService {

    private static final Set<String> EXCHANGES =
            Set.of("NSE", "BSE", "NASDAQ");

    private final MarketDataIntegration marketData;
    private final FinancialPricingEngine pricingEngine;

    public MultiStockPricingService(
            MarketDataIntegration marketData,
            FinancialPricingEngine pricingEngine) {
        this.marketData = marketData;
        this.pricingEngine = pricingEngine;
    }

    public MultiStockResponse price(MultiStockRequest request) {

        if (request == null || request.stocks() == null
                || request.stocks().isEmpty()) {
            throw new IllegalArgumentException(
                    "Add at least one stock.");
        }

        if (request.stocks().size() > 30) {
            throw new IllegalArgumentException(
                    "Maximum 30 stocks per request.");
        }

        List<MarketDataIntegration.Instrument> instruments =
                new ArrayList<>();

        for (var stock : request.stocks()) {

            if (stock == null) {
                throw new IllegalArgumentException(
                        "Stock entry cannot be empty.");
            }

            String symbol = requireText(
                    stock.symbol(), "Symbol").toUpperCase(Locale.ROOT);

            String exchange = requireText(
                    stock.exchange(), "Exchange").toUpperCase(Locale.ROOT);

            if (!EXCHANGES.contains(exchange)) {
                throw new IllegalArgumentException(
                        "Unsupported exchange: " + exchange);
            }

            if (!symbol.matches("[A-Z0-9._-]{1,25}")) {
                throw new IllegalArgumentException(
                        "Invalid symbol: " + symbol);
            }

            positive(stock.volatility(), "Volatility");
            nonNegative(stock.timeToMaturity(), "Maturity");

            if (stock.strikePrice() != null) {
                positive(stock.strikePrice(), "Strike price");
            }

            instruments.add(
                    new MarketDataIntegration.Instrument(
                            symbol, exchange));
        }

        // Fetch prices once for the entire basket.
        Map<String, MarketDataIntegration.Quote> quotes;

        try {
            quotes = marketData.fetchPrices(instruments);
        } catch (Exception ex) {
            // Preserve the batch response if provider retrieval fails.
            quotes = Collections.emptyMap();
        }

        List<StockOptionResult> results = new ArrayList<>();

        for (int i = 0; i < request.stocks().size(); i++) {

            var stock = request.stocks().get(i);
            var instrument = instruments.get(i);

            try {
                var quote = quotes.get(instrument.key());

                if (quote == null ||
                        !Double.isFinite(quote.price()) ||
                        quote.price() <= 0) {

                    results.add(unavailable(stock, instrument,
                            "Market price unavailable."));
                    continue;
                }

                double strike = stock.strikePrice() == null
                        ? quote.price()
                        : stock.strikePrice();

                double rate = effectiveRate(stock, request);

                PricingRequest pricing = new PricingRequest();

                pricing.setStockPrice(quote.price());
                pricing.setStrikePrice(strike);
                pricing.setInterestRate(rate);
                pricing.setVolatility(stock.volatility());
                pricing.setTimeToMaturity(stock.timeToMaturity());

                double call = pricingEngine.calculateCall(pricing);
                double put = pricingEngine.calculatePut(pricing);

                results.add(new StockOptionResult(
                        instrument.symbol(),
                        instrument.exchange(),
                        currency(instrument.exchange()),
                        quote.price(),
                        strike,
                        stock.volatility(),
                        stock.timeToMaturity(),
                        rate,
                        call,
                        put,
                        "LATEST_PRICE",
                        quote.fetchedAt(),
                        "Calculated successfully."
                ));

            } catch (Exception ex) {

                results.add(unavailable(
                        stock, instrument,
                        "Calculation failed: " + ex.getMessage()));
            }
        }

        int successful = (int) results.stream()
                .filter(r -> !"UNAVAILABLE".equals(
                        r.marketDataStatus()))
                .count();

        String status = successful == results.size()
                ? "SUCCESS"
                : successful == 0
                ? "NO_DATA"
                : "PARTIAL_SUCCESS";

        return new MultiStockResponse(
                status,
                "Twelve Data",
                Instant.now(),
                results.size(),
                successful,
                results
        );
    }

    private StockOptionResult unavailable(
            MultiStockRequest.StockOptionRequest stock,
            MarketDataIntegration.Instrument instrument,
            String message) {

        return new StockOptionResult(
                instrument.symbol(),
                instrument.exchange(),
                currency(instrument.exchange()),
                0,
                stock.strikePrice() == null ? 0 : stock.strikePrice(),
                stock.volatility(),
                stock.timeToMaturity(),
                stock.interestRate() == null ? 0 : stock.interestRate(),
                0,
                0,
                "UNAVAILABLE",
                Instant.now(),
                message
        );
    }

    private double effectiveRate(
            MultiStockRequest.StockOptionRequest stock,
            MultiStockRequest request) {

        double rate = stock.interestRate() != null
                ? stock.interestRate()
                : request.interestRate() != null
                ? request.interestRate()
                : 0.06;

        if (!Double.isFinite(rate)) {
            throw new IllegalArgumentException(
                    "Invalid interest rate.");
        }

        return rate;
    }

    private String currency(String exchange) {
        return "NASDAQ".equals(exchange) ? "USD" : "INR";
    }

    private String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    field + " is required.");
        }
        return value.trim();
    }

    private void positive(Double value, String field) {
        if (value == null || !Double.isFinite(value)
                || value <= 0) {
            throw new IllegalArgumentException(
                    field + " must be positive.");
        }
    }

    private void nonNegative(Double value, String field) {
        if (value == null || !Double.isFinite(value)
                || value < 0) {
            throw new IllegalArgumentException(
                    field + " must be zero or greater.");
        }
    }
}

