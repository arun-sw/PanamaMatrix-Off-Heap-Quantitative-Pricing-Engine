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
    private static final Set<String> EXCHANGES = Set.of("NSE", "BSE", "NASDAQ");
    private final MarketDataIntegration marketData;
    private final FinancialPricingEngine pricingEngine;

    public MultiStockPricingService(MarketDataIntegration marketData, FinancialPricingEngine pricingEngine) {
        this.marketData = marketData;
        this.pricingEngine = pricingEngine;
    }

    public MultiStockResponse price(MultiStockRequest request) {
        if (request == null || request.stocks() == null || request.stocks().isEmpty())
            throw new IllegalArgumentException("Add at least one stock to calculate.");
        if (request.stocks().size() > 30) throw new IllegalArgumentException("Maximum 30 stocks per request.");
        List<MarketDataIntegration.Instrument> instruments = new ArrayList<>();
        for (var stock : request.stocks()) {
            if (stock == null) throw new IllegalArgumentException("Stock entry cannot be empty.");
            String symbol = requireText(stock.symbol(), "Stock symbol").toUpperCase(Locale.ROOT);
            String exchange = requireText(stock.exchange(), "Exchange").toUpperCase(Locale.ROOT);
            if (!EXCHANGES.contains(exchange)) throw new IllegalArgumentException("Unsupported exchange: " + exchange + ". Use NSE, BSE or NASDAQ.");
            if (!symbol.matches("[A-Z0-9._-]{1,25}")) throw new IllegalArgumentException("Invalid stock symbol: " + symbol);
            positive(stock.volatility(), "Volatility");
            nonNegative(stock.timeToMaturity(), "Time to maturity");
            if (stock.strikePrice() != null) positive(stock.strikePrice(), "Strike price");
            if (stock.interestRate() != null && !Double.isFinite(stock.interestRate())) throw new IllegalArgumentException("Interest rate must be finite.");
            instruments.add(new MarketDataIntegration.Instrument(symbol, exchange));
        }
        Map<String, MarketDataIntegration.Quote> quotes = marketData.fetchPrices(instruments);
        List<StockOptionResult> results = new ArrayList<>();
        for (int i = 0; i < request.stocks().size(); i++) {
            var stock = request.stocks().get(i);
            var instrument = instruments.get(i);
            var quote = quotes.get(instrument.key());
            if (quote == null) {
                results.add(new StockOptionResult(instrument.symbol(), instrument.exchange(), currency(instrument.exchange()),
                        0, stock.strikePrice() == null ? 0 : stock.strikePrice(), stock.volatility(), stock.timeToMaturity(),
                        effectiveRate(stock, request), 0, 0, "UNAVAILABLE", Instant.now(),
                        "No price returned for this symbol/exchange. Check the symbol and Twelve Data exchange access."));
                continue;
            }
            double strike = stock.strikePrice() == null ? quote.price() : stock.strikePrice();
            PricingRequest pricing = new PricingRequest();
            pricing.setStockPrice(quote.price());
            pricing.setStrikePrice(strike);
            pricing.setInterestRate(effectiveRate(stock, request));
            pricing.setVolatility(stock.volatility());
            pricing.setTimeToMaturity(stock.timeToMaturity());
            results.add(new StockOptionResult(instrument.symbol(), instrument.exchange(), currency(instrument.exchange()),
                    quote.price(), strike, stock.volatility(), stock.timeToMaturity(), pricing.getInterestRate(),
                    pricingEngine.calculateCall(pricing), pricingEngine.calculatePut(pricing), "LATEST_PRICE", quote.fetchedAt(),
                    "Price fetch time is shown; provider may return delayed data depending on plan and exchange."));
        }
        int successful = (int) results.stream().filter(r -> !"UNAVAILABLE".equals(r.marketDataStatus())).count();
        return new MultiStockResponse(successful == results.size() ? "SUCCESS" : successful == 0 ? "NO_DATA" : "PARTIAL_SUCCESS",
                "Twelve Data", Instant.now(), results.size(), successful, results);
    }

    private double effectiveRate(MultiStockRequest.StockOptionRequest stock, MultiStockRequest request) {
        double rate = stock.interestRate() != null ? stock.interestRate() : request.interestRate() != null ? request.interestRate() : 0.06;
        if (!Double.isFinite(rate)) throw new IllegalArgumentException("Interest rate must be finite.");
        return rate;
    }
    private String currency(String exchange) { return "NASDAQ".equals(exchange) ? "USD" : "INR"; }
    private String requireText(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " is required.");
        return value.trim();
    }
    private void positive(Double value, String field) {
        if (value == null || !Double.isFinite(value) || value <= 0) throw new IllegalArgumentException(field + " must be a positive number.");
    }
    private void nonNegative(Double value, String field) {
        if (value == null || !Double.isFinite(value) || value < 0) throw new IllegalArgumentException(field + " must be zero or greater.");
    }
}
