package com.panama.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Component
public class MarketDataIntegration {
    private static final String BASE_URL = "https://api.twelvedata.com/price";
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public MarketDataIntegration(HttpClient marketHttpClient, ObjectMapper objectMapper) {
        this.httpClient = marketHttpClient;
        this.objectMapper = objectMapper;
    }

    public Map<String, Quote> fetchPrices(List<Instrument> instruments) {
        String apiKey = System.getenv("TWELVE_DATA_API_KEY");

        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException(
                    "TWELVE_DATA_API_KEY is not configured."
            );
        }

        apiKey = apiKey.trim();
        if (instruments == null || instruments.isEmpty()) return Map.of();

        // Twelve Data accepts comma-separated symbols for batch price requests.
        String symbols = String.join(",",
                instruments.stream()
                        .map(Instrument::providerSymbol)
                        .toList()
        );

        String url = BASE_URL
                + "?symbol="
                + URLEncoder.encode(symbols, StandardCharsets.UTF_8)
                + "&apikey="
                + URLEncoder.encode(apiKey, StandardCharsets.UTF_8);

        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json")
                .GET()
                .build();
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException(
                        "Twelve Data API error. HTTP Status: "
                                + response.statusCode()
                                + ", Response: "
                                + response.body()
                );
            }
            JsonNode root = objectMapper.readTree(response.body());
            if (root.has("status") && "error".equalsIgnoreCase(root.path("status").asText())) {
                throw new IllegalStateException("Twelve Data: " + root.path("message").asText("market data request failed"));
            }
            Map<String, Quote> quotes = new HashMap<>();
            Instant fetchedAt = Instant.now();
            for (Instrument instrument : instruments) {
                JsonNode node = findInstrumentNode(root, instrument);
                if (node == null || !node.has("price")) continue;
                double price;
                try { price = Double.parseDouble(node.path("price").asText()); }
                catch (NumberFormatException ex) { continue; }
                if (Double.isFinite(price) && price > 0) {
                    quotes.put(instrument.key(), new Quote(instrument.symbol(), instrument.exchange(), price, fetchedAt));
                }
            }
            return quotes;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Market data request was interrupted", ex);
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("Unable to read market data response: " + ex.getMessage(), ex);
        }
    }

    private JsonNode findInstrumentNode(JsonNode root, Instrument instrument) {
        if (root.has("price")) return root;
        String[] keys = {
                instrument.providerSymbol(), instrument.symbol() + ":" + instrument.exchange(),
                instrument.symbol(), instrument.symbol().toUpperCase(Locale.ROOT)
        };
        for (String key : keys) if (root.has(key)) return root.get(key);
        Iterator<Map.Entry<String, JsonNode>> fields = root.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            String key = entry.getKey().toUpperCase(Locale.ROOT);
            if (key.startsWith(instrument.symbol().toUpperCase(Locale.ROOT)) && entry.getValue().has("price")) return entry.getValue();
        }
        return null;
    }

    public record Instrument(String symbol, String exchange) {
        public String key() { return symbol.toUpperCase(Locale.ROOT) + ":" + exchange.toUpperCase(Locale.ROOT); }
        public String providerSymbol() { return exchange.equalsIgnoreCase("NASDAQ") ? symbol : symbol + ":" + exchange; }
    }
    public record Quote(String symbol, String exchange, double price, Instant fetchedAt) {}
}
