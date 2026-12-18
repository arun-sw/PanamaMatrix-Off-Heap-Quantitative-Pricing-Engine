
package com.panamamatrix.finance;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BlackScholesValidationTest {

    private final BlackScholesService service =
            new BlackScholesService();

    @Test
    void shouldRejectZeroStockPrice() {
        assertThrows(IllegalArgumentException.class, () ->
                service.calculateCallPrice(
                        0.0, 100.0, 1.0, 0.05, 0.20
                )
        );
    }

    @Test
    void shouldRejectNegativeStrikePrice() {
        assertThrows(IllegalArgumentException.class, () ->
                service.calculateCallPrice(
                        100.0, -100.0, 1.0, 0.05, 0.20
                )
        );
    }

    @Test
    void shouldRejectNegativeTimeToExpiry() {
        assertThrows(IllegalArgumentException.class, () ->
                service.calculateCallPrice(
                        100.0, 100.0, -1.0, 0.05, 0.20
                )
        );
    }

    @Test
    void shouldRejectZeroVolatilityBeforeExpiry() {
        assertThrows(IllegalArgumentException.class, () ->
                service.calculateCallPrice(
                        100.0, 100.0, 1.0, 0.05, 0.0
                )
        );
    }

    @Test
    void shouldRejectInfiniteStockPrice() {
        assertThrows(IllegalArgumentException.class, () ->
                service.calculateCallPrice(
                        Double.POSITIVE_INFINITY,
                        100.0, 1.0, 0.05, 0.20
                )
        );
    }
}
