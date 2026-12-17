
package com.panamamatrix.finance;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OptionGreeksTest {

    @Test
    void shouldCalculateCallGreeks() {
        OptionGreeks greeks = OptionGreeks.calculate(
                100.0, 100.0, 1.0,
                0.05, 0.20, OptionType.CALL
        );

        assertTrue(greeks.getDelta() > 0.0);
        assertTrue(greeks.getDelta() < 1.0);
        assertTrue(greeks.getGamma() > 0.0);
        assertTrue(greeks.getVega() > 0.0);
        assertTrue(greeks.getTheta() < 0.0);
    }

    @Test
    void shouldCalculatePutGreeks() {
        OptionGreeks greeks = OptionGreeks.calculate(
                100.0, 100.0, 1.0,
                0.05, 0.20, OptionType.PUT
        );

        assertTrue(greeks.getDelta() < 0.0);
        assertTrue(greeks.getDelta() > -1.0);
        assertTrue(greeks.getGamma() > 0.0);
        assertTrue(greeks.getVega() > 0.0);
        assertTrue(greeks.getTheta() < 0.0);
    }

    @Test
    void shouldRejectZeroTimeToExpiry() {
        assertThrows(IllegalArgumentException.class, () ->
                OptionGreeks.calculate(
                        100.0, 100.0, 0.0,
                        0.05, 0.20, OptionType.CALL
                )
        );
    }

    @Test
    void shouldRejectZeroVolatility() {
        assertThrows(IllegalArgumentException.class, () ->
                OptionGreeks.calculate(
                        100.0, 100.0, 1.0,
                        0.05, 0.0, OptionType.CALL
                )
        );
    }

    @Test
    void shouldRejectNullOptionType() {
        assertThrows(IllegalArgumentException.class, () ->
                OptionGreeks.calculate(
                        100.0, 100.0, 1.0,
                        0.05, 0.20, null
                )
        );
    }
}
