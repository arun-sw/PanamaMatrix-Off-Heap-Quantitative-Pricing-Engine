package com.panama.dto;

import java.time.Instant;

public record StockOptionResult(
        String symbol,
        String exchange,
        String currency,
        double marketPrice,
        double strikePrice,
        double volatility,
        double timeToMaturity,
        double interestRate,
        double callPrice,
        double putPrice,
        String marketDataStatus,
        Instant priceFetchedAt,
        String message
) {}
