
package com.panama.integration;

import java.util.Locale;

public record Instrument(
        String symbol,
        String exchange
) {

    public Instrument {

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

        symbol = symbol.trim().toUpperCase(Locale.ROOT);
        exchange = exchange.trim().toUpperCase(Locale.ROOT);

        if (!symbol.matches("[A-Z0-9._-]{1,25}")) {
            throw new IllegalArgumentException(
                    "Invalid stock symbol: " + symbol
            );
        }

        if (!exchange.equals("NSE")
                && !exchange.equals("BSE")
                && !exchange.equals("NASDAQ")) {

            throw new IllegalArgumentException(
                    "Unsupported exchange: " + exchange
            );
        }
    }

    public String key() {
        return symbol + ":" + exchange;
    }

    public String providerSymbol() {

        if ("NASDAQ".equals(exchange)) {
            return symbol;
        }

        return symbol + ":" + exchange;
    }
}

