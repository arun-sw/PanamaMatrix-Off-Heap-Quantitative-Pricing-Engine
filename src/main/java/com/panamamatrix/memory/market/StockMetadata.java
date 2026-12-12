package com.panamamatrix.memory.market;

import java.util.Locale;
import java.util.Objects;

/**
 * Heap-resident metadata describing an NSE-listed equity instrument mapped to an off-heap
 * numerical slot inside {@link MarketDataOffHeapStore}.
 *
 * @param stockId     unique non-negative numeric identifier for the stock
 * @param symbol      ticker symbol (e.g., {@code RELIANCE}, {@code TCS}); trimmed and non-blank
 * @param companyName full company name; trimmed and non-blank
 */
public record StockMetadata(int stockId, String symbol, String companyName) {

    public StockMetadata {
        if (stockId < 0) {
            throw new IllegalArgumentException("Stock identifier must be non-negative, got: " + stockId);
        }
        Objects.requireNonNull(symbol, "Stock symbol must not be null");
        Objects.requireNonNull(companyName, "Company name must not be null");
        symbol = symbol.trim().toUpperCase(Locale.ROOT);
        companyName = companyName.trim();
        if (symbol.isEmpty()) {
            throw new IllegalArgumentException("Stock symbol must not be blank");
        }
        if (companyName.isEmpty()) {
            throw new IllegalArgumentException("Company name must not be blank");
        }
    }
}
