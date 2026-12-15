
package com.panamamatrix.finance;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BlackScholesServiceTest {

    private final BlackScholesService service =
            new BlackScholesService();

    @Test
    void shouldCalculateCallOptionPrice() {
        double price = service.calculateCallPrice(
                100.0, 100.0, 1.0, 0.05, 0.20
        );

        assertEquals(10.45, price, 0.02);
    }

    @Test
    void shouldCalculatePutOptionPrice() {
        double price = service.calculatePutPrice(
                100.0, 100.0, 1.0, 0.05, 0.20
        );

        assertEquals(5.57, price, 0.02);
    }

    @Test
    void shouldCalculateCallIntrinsicValueAtExpiry() {
        double price = service.calculateCallPrice(
                120.0, 100.0, 0.0, 0.05, 0.20
        );

        assertEquals(20.0, price, 0.0001);
    }

    @Test
    void shouldCalculatePutIntrinsicValueAtExpiry() {
        double price = service.calculatePutPrice(
                80.0, 100.0, 0.0, 0.05, 0.20
        );

        assertEquals(20.0, price, 0.0001);
    }

    @Test
    void shouldRejectInvalidStockPrice() {
        assertThrows(IllegalArgumentException.class, () ->
                service.calculateCallPrice(
                        -100.0, 100.0, 1.0, 0.05, 0.20
                )
        );
    }

    @Test
    void shouldRejectInvalidVolatility() {
        assertThrows(IllegalArgumentException.class, () ->
                service.calculateCallPrice(
                        100.0, 100.0, 1.0, 0.05, -0.20
                )
        );
    }
}
