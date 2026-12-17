package com.panama.dto;

import java.util.List;

public record MultiStockRequest(Double interestRate, List<StockOptionRequest> stocks) {
    public record StockOptionRequest(
            String symbol,
            String exchange,
            Double strikePrice,
            Double volatility,
            Double timeToMaturity,
            Double interestRate
    ) {}
}
