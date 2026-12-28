
package com.panama.controller;

import com.panama.service.MarketDataService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.List;

@RestController
@RequestMapping("/api/market")
public class MarketDataController {

    private final MarketDataService marketDataService;

    public MarketDataController(MarketDataService marketDataService) {
        this.marketDataService = marketDataService;
    }

    /**
     * Retrieve market price for a single stock.
     *
     * Example:
     * GET /api/market/price?symbol=AAPL
     */
    @GetMapping("/price")
    public ResponseEntity<?> getMarketPrice(
            @RequestParam String symbol) {

        if (symbol == null || symbol.isBlank()) {
            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "status", "ERROR",
                            "message", "Stock symbol is required."
                    ));
        }

        Object result = marketDataService.getLatestPrice(
                symbol.trim()
        );

        return ResponseEntity.ok(result);
    }

    /**
     * Retrieve prices for multiple stocks.
     *
     * Example:
     * GET /api/market/prices?symbols=AAPL,MSFT,GOOGL
     */
    @GetMapping("/prices")
    public ResponseEntity<?> getMultipleMarketPrices(
            @RequestParam List<String> symbols) {

        if (symbols == null || symbols.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "status", "ERROR",
                            "message", "At least one stock symbol is required."
                    ));
        }

        List<String> cleanedSymbols = symbols.stream()
                .filter(symbol -> symbol != null && !symbol.isBlank())
                .map(String::trim)
                .distinct()
                .toList();

        if (cleanedSymbols.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(Map.of(
                            "status", "ERROR",
                            "message", "Valid stock symbols are required."
                    ));
        }

        Object result = marketDataService.getMultiplePrices(
                cleanedSymbols
        );

        return ResponseEntity.ok(result);
    }

    /**
     * Health/status endpoint for market data integration.
     *
     * Example:
     * GET /api/market/status
     */
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getMarketDataStatus() {

        return ResponseEntity.ok(
                Map.of(
                        "status", "SUCCESS",
                        "service", "Market Data Integration",
                        "provider", "Twelve Data",
                        "message", "Market data API endpoint is available."
                )
        );
    }
}
