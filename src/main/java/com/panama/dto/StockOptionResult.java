
package com.panama.dto;

public record StockOptionResult(

        String symbol,

        String exchange,

        double stockPrice,

        double strikePrice,

        String optionType,

        double optionPrice,

        String status,

        String message,

        long executionTimeNs

) {
}
