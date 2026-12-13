
package com.panamamatrix.finance;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MonteCarloServiceTest {

    private final MonteCarloService service =
            new MonteCarloService();

    @Test
    void shouldReturnPositiveCallPrice() {
        double price = service.calculatePrice(
                100.0, 100.0, 1.0,
                0.05, 0.20, 100000,
                OptionType.CALL, 42L
        );

        assertTrue(price > 0.0);
    }

    @Test
    void shouldReturnPositivePutPrice() {
        double price = service.calculatePrice(
                100.0, 100.0, 1.0,
                0.05, 0.20, 100000,
                OptionType.PUT, 42L
        );

        assertTrue(price > 0.0);
    }

    @Test
    void shouldProduceSameResultForSameSeed() {
        double first = service.calculatePrice(
                100.0, 100.0, 1.0,
                0.05, 0.20, 10000,
                OptionType.CALL, 123L
        );

        double second = service.calculatePrice(
                100.0, 100.0, 1.0,
                0.05, 0.20, 10000,
                OptionType.CALL, 123L
        );

        assertEquals(first, second);
    }

    @Test
    void shouldRejectInvalidSimulationCount() {
        assertThrows(IllegalArgumentException.class, () ->
                service.calculatePrice(
                        100.0, 100.0, 1.0,
                        0.05, 0.20, 0,
                        OptionType.CALL, 42L
                )
        );
    }

    @Test
    void shouldRejectNullOptionType() {
        assertThrows(IllegalArgumentException.class, () ->
                service.calculatePrice(
                        100.0, 100.0, 1.0,
                        0.05, 0.20, 1000,
                        null, 42L
                )
        );
    }
}
