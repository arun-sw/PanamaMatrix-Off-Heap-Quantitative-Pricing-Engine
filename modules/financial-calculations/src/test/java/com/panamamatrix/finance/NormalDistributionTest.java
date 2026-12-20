
package com.panamamatrix.finance;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NormalDistributionTest {

    @Test
    void shouldReturnHalfAtZero() {
        assertEquals(
                0.5,
                NormalDistribution.cdf(0.0),
                0.00001
        );
    }

    @Test
    void shouldCalculatePositiveValue() {
        assertEquals(
                0.84134,
                NormalDistribution.cdf(1.0),
                0.0002
        );
    }

    @Test
    void shouldCalculateNegativeValue() {
        assertEquals(
                0.15866,
                NormalDistribution.cdf(-1.0),
                0.0002
        );
    }

    @Test
    void shouldReturnValueCloseToOneForLargePositiveInput() {
        assertTrue(NormalDistribution.cdf(5.0) > 0.999);
    }

    @Test
    void shouldReturnValueCloseToZeroForLargeNegativeInput() {
        assertTrue(NormalDistribution.cdf(-5.0) < 0.001);
    }

    @Test
    void shouldMaintainSymmetry() {
        double positive = NormalDistribution.cdf(1.5);
        double negative = NormalDistribution.cdf(-1.5);

        assertEquals(1.0, positive + negative, 0.00001);
    }
}
