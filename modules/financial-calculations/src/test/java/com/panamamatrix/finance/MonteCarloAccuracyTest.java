
package com.panamamatrix.finance;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MonteCarloAccuracyTest {

    private final MonteCarloService monteCarlo =
            new MonteCarloService();

    private final BlackScholesService blackScholes =
            new BlackScholesService();

    @Test
    void shouldProduceAccurateCallPrice() {

        double expected = blackScholes.calculateCallPrice(
                100.0, 100.0, 1.0, 0.05, 0.20
        );

        double actual = monteCarlo.calculatePrice(
                100.0, 100.0, 1.0,
                0.05, 0.20, 250000,
                OptionType.CALL, 2026L
        );

        assertEquals(expected, actual, 0.20,
                "Monte Carlo Call price should be close to Black-Scholes price");
    }

    @Test
    void shouldProduceAccuratePutPrice() {

        double expected = blackScholes.calculatePutPrice(
                100.0, 100.0, 1.0, 0.05, 0.20
        );

        double actual = monteCarlo.calculatePrice(
                100.0, 100.0, 1.0,
                0.05, 0.20, 250000,
                OptionType.PUT, 2026L
        );

        assertEquals(expected, actual, 0.20,
                "Monte Carlo Put price should be close to Black-Scholes price");
    }
}
