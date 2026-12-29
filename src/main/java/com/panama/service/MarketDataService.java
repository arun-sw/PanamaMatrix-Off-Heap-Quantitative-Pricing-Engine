
package com.panama.service;

import com.panama.integration.Instrument;
import com.panama.integration.MarketDataIntegration;
import com.panama.integration.MarketDataIntegration.Quote;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class MarketDataService {

    private final MarketDataIntegration marketDataIntegration;

    @Value("${app.market-data.default-exchange:NASDAQ}")
    private String defaultExchange;

    public MarketDataService(
            MarketDataIntegration marketDataIntegration) {
        this.marketDataIntegration = marketDataIntegration;
    }

    /**
     * Gets the latest price using the configured default exchange.
     */
    public double getLatestPrice(String symbol) {
        return getLatestPrice(symbol, defaultExchange);
    }

    /**
     * Gets the latest price for a stock and exchange.
     */
    public double getLatestPrice(String symbol, String exchange) {

        Instrument instrument = createInstrument(symbol, exchange);

        Map<String, Quote> prices =
                marketDataIntegration.fetchPrices(List.of(instrument));

        Quote quote = prices.get(instrument.key());

        if (quote == null) {
            throw new IllegalStateException(
                    "Price unavailable for " + instrument.key()
                            + ". Check the symbol, exchange permissions, "
                            + "and Twelve Data API response."
            );
        }

        return quote.price();
    }

    /**
     * Gets prices for multiple symbols using the default exchange.
     */
    public Map<String, Object> getMultiplePrices(List<String> symbols) {
        return getMultiplePrices(symbols, defaultExchange);
    }

    /**
     * Gets prices for multiple symbols on a specified exchange.
     */
    public Map<String, Object> getMultiplePrices(
            List<String> symbols,
            String exchange) {

        Map<String, Object> results = new LinkedHashMap<>();

        if (symbols == null || symbols.isEmpty()) {
            return results;
        }

        List<Instrument> instruments = new ArrayList<>();

        for (String symbol : symbols) {
            try {
                instruments.add(createInstrument(symbol, exchange));
            } catch (IllegalArgumentException exception) {
                String key = symbol == null ? "UNKNOWN" : symbol;

                results.put(key, Map.of(
                        "status", "FAILED",
                        "message", exception.getMessage()
                ));
            }
        }

        if (instruments.isEmpty()) {
            return results;
        }

        try {
            Map<String, Quote> prices =
                    marketDataIntegration.fetchPrices(instruments);

            for (Instrument instrument : instruments) {

                Quote quote = prices.get(instrument.key());

                if (quote == null) {
                    results.put(instrument.key(), Map.of(
                            "status", "FAILED",
                            "message", "Price unavailable from market data provider."
                    ));
                    continue;
                }

                Map<String, Object> priceDetails =
                        new LinkedHashMap<>();

                priceDetails.put("status", "SUCCESS");
                priceDetails.put("symbol", quote.symbol());
                priceDetails.put("exchange", quote.exchange());
                priceDetails.put("price", quote.price());
                priceDetails.put("fetchedAt", quote.fetchedAt());

                results.put(instrument.key(), priceDetails);
            }

        } catch (RuntimeException exception) {

            for (Instrument instrument : instruments) {
                results.put(instrument.key(), Map.of(
                        "status", "FAILED",
                        "message", exception.getMessage() == null
                                ? "Market data request failed."
                                : exception.getMessage()
                ));
            }
        }

        return results;
    }

    /**
     * Creates and validates an instrument.
     */
    private Instrument createInstrument(
            String symbol,
            String exchange) {

        if (symbol == null || symbol.isBlank()) {
            throw new IllegalArgumentException(
                    "Stock symbol cannot be empty."
            );
        }

        if (exchange == null || exchange.isBlank()) {
            throw new IllegalArgumentException(
                    "Exchange cannot be empty."
            );
        }

        return new Instrument(symbol, exchange);
    }

    /**
     * Clears the market price cache.
     */
    public void clearCache() {
        marketDataIntegration.clearCache();
    }
}
