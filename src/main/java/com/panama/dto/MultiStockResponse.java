package com.panama.dto;

import java.time.Instant;
import java.util.List;

public record MultiStockResponse(
        String status,
        String provider,
        Instant fetchedAt,
        int requestedCount,
        int successfulCount,
        List<StockOptionResult> results
) {}