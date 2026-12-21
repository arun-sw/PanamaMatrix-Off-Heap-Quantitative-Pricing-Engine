
package com.panama.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class MarketDataIntegration {

    private static final Logger log =
            LoggerFactory.getLogger(MarketDataIntegration.class);

    private static final String BASE_URL =
            "https://api.twelvedata.com/price";

    private static final long CACHE_DURATION_SECONDS = 60;

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    private final Map<String, CachedQuote> priceCache =
            new ConcurrentHashMap<>();

    public MarketDataIntegration(
            HttpClient httpClient,
            ObjectMapper objectMapper
    ) {
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    public synchronized Map<String, Quote> fetchPrices(
            List<Instrument> instruments
    ) {

        Map<String, Quote> results = new LinkedHashMap<>();

        if (instruments == null || instruments.isEmpty()) {
            return results;
        }

        String apiKey = System.getenv("TWELVE_DATA_API_KEY");

        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "TWELVE_DATA_API_KEY environment variable is not configured."
            );
        }

        apiKey = apiKey.trim();

        Instant now = Instant.now();

        List<Instrument> instrumentsToFetch = new ArrayList<>();

        // Step 1: Check cache.
        for (Instrument instrument : instruments) {

            String cacheKey = instrument.key();

            CachedQuote cached = priceCache.get(cacheKey);

            if (cached != null && now.isBefore(cached.expiresAt())) {

                results.put(cacheKey, cached.quote());

                log.info("Using cached price for {}", cacheKey);

            } else {

                instrumentsToFetch.add(instrument);
            }
        }

        // Step 2: Return if every price is cached.
        if (instrumentsToFetch.isEmpty()) {
            log.info("All requested market prices were found in cache.");
            return results;
        }

        // Step 3: Prepare provider symbols.
        String symbols = instrumentsToFetch.stream()
                .map(Instrument::providerSymbol)
                .reduce((first, second) -> first + "," + second)
                .orElse("");

        log.info(
                "Fetching {} missing instrument prices from Twelve Data: {}",
                instrumentsToFetch.size(),
                symbols
        );

        try {

            String encodedSymbols = URLEncoder.encode(
                    symbols,
                    StandardCharsets.UTF_8
            );

            String encodedApiKey = URLEncoder.encode(
                    apiKey,
                    StandardCharsets.UTF_8
            );

            String requestUrl =
                    BASE_URL
                            + "?symbol=" + encodedSymbols
                            + "&apikey=" + encodedApiKey;

            // Step 4: Build HTTP request.
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(requestUrl))
                    .timeout(Duration.ofSeconds(20))
                    .header("Accept", "application/json")
                    .GET()
                    .build();

            // Step 5: Call Twelve Data.
            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() < 200
                    || response.statusCode() >= 300) {

                throw new IllegalStateException(
                        "Twelve Data HTTP error: "
                                + response.statusCode()
                );
            }

            // Step 6: Parse JSON response.
            JsonNode root = objectMapper.readTree(response.body());

            if (root == null || root.isNull()) {
                throw new IllegalStateException(
                        "Twelve Data returned an empty response."
                );
            }

            // Handle a top-level provider error.
            if ("error".equalsIgnoreCase(
                    root.path("status").asText()
            )) {

                int code = root.path("code").asInt();

                String message = root.path("message")
                        .asText("Unknown provider error");

                throw new IllegalStateException(
                        "Twelve Data API error (" + code + "): " + message
                );
            }

            // Step 7: Extract individual stock prices.
            for (Instrument instrument : instrumentsToFetch) {

                JsonNode instrumentNode = findInstrumentNode(
                        root,
                        instrument,
                        instrumentsToFetch.size()
                );

                if (instrumentNode == null) {

                    log.warn(
                            "No response returned for {}",
                            instrument.key()
                    );

                    continue;
                }

                // Handle individual symbol errors.
                if ("error".equalsIgnoreCase(
                        instrumentNode.path("status").asText()
                )) {

                    int errorCode =
                            instrumentNode.path("code").asInt();

                    String errorMessage =
                            instrumentNode.path("message")
                                    .asText("Unknown provider error");

                    if (errorCode == 403) {

                        log.warn(
                                "PLAN RESTRICTION for {}: {}",
                                instrument.key(),
                                errorMessage
                        );

                    } else {

                        log.warn(
                                "Provider error for {} ({}): {}",
                                instrument.key(),
                                errorCode,
                                errorMessage
                        );
                    }

                    continue;
                }

                // Read price.
                JsonNode priceNode = instrumentNode.get("price");

                if (priceNode == null || priceNode.isNull()) {

                    log.warn(
                            "Price field missing for {}",
                            instrument.key()
                    );

                    continue;
                }

                double price;

                try {

                    price = Double.parseDouble(priceNode.asText());

                } catch (NumberFormatException exception) {

                    log.warn(
                            "Invalid price returned for {}",
                            instrument.key()
                    );

                    continue;
                }

                if (!Double.isFinite(price) || price <= 0) {

                    log.warn(
                            "Invalid or non-positive price for {}",
                            instrument.key()
                    );

                    continue;
                }

                // Step 8: Create quote.
                Instant fetchedAt = Instant.now();

                Quote quote = new Quote(
                        instrument.symbol(),
                        instrument.exchange(),
                        price,
                        fetchedAt
                );

                // Step 9: Cache successful price.
                priceCache.put(
                        instrument.key(),
                        new CachedQuote(
                                quote,
                                fetchedAt.plusSeconds(
                                        CACHE_DURATION_SECONDS
                                )
                        )
                );

                results.put(instrument.key(), quote);

                log.info(
                        "Market price received: {} = {}",
                        instrument.key(),
                        price
                );
            }

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                    "Market data request was interrupted.",
                    exception
            );

        } catch (IOException exception) {

            throw new IllegalStateException(
                    "Unable to read Twelve Data response.",
                    exception
            );
        }

        return results;
    }

    // Find the JSON node for a requested instrument.
    private JsonNode findInstrumentNode(
            JsonNode root,
            Instrument instrument,
            int requestedCount
    ) {

        if (requestedCount == 1 && root.has("price")) {
            return root;
        }

        String providerSymbol = instrument.providerSymbol();
        String instrumentKey = instrument.key();
        String symbol = instrument.symbol();

        JsonNode node;

        node = findIgnoreCase(root, providerSymbol);

        if (node != null) {
            return node;
        }

        node = findIgnoreCase(root, instrumentKey);

        if (node != null) {
            return node;
        }

        node = findIgnoreCase(root, symbol);

        if (node != null) {
            return node;
        }

        // Fallback: search response keys.
        if (root.isObject()) {

            var fields = root.fields();

            while (fields.hasNext()) {

                var field = fields.next();

                String fieldName = field.getKey()
                        .toUpperCase(Locale.ROOT);

                if (fieldName.equals(
                        symbol.toUpperCase(Locale.ROOT)
                ) || fieldName.startsWith(
                        symbol.toUpperCase(Locale.ROOT) + ":"
                )) {

                    return field.getValue();
                }
            }
        }

        return null;
    }

    // Case-insensitive JSON field lookup.
    private JsonNode findIgnoreCase(
            JsonNode root,
            String fieldName
    ) {

        if (root == null || !root.isObject()) {
            return null;
        }

        var fields = root.fields();

        while (fields.hasNext()) {

            var field = fields.next();

            if (field.getKey().equalsIgnoreCase(fieldName)) {
                return field.getValue();
            }
        }

        return null;
    }

    // Clear cached prices.
    public void clearCache() {

        priceCache.clear();

        log.info("Market price cache cleared.");
    }

    private record CachedQuote(
            Quote quote,
            Instant expiresAt
    ) {
    }

    public record Quote(
            String symbol,
            String exchange,
            double price,
            Instant fetchedAt
    ) {
    }
}

