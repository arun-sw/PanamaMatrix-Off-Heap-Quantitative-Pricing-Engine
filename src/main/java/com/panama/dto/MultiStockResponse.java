
package com.panama.dto;

import java.time.LocalDateTime;
import java.util.List;

public record MultiStockResponse(

        String status,

        String message,

        String exchange,

        String optionType,

        int totalStocks,

        int successfulStocks,

        int failedStocks,

        long executionTimeNs,

        LocalDateTime timestamp,

        List<StockOptionResult> results

) {

    public MultiStockResponse {

        results = results == null
                ? List.of()
                : List.copyOf(results);
    }
}
