package com.panamamatrix.memory.example;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.panamamatrix.memory.example.FinancialOffHeapExample.ExampleExecutionResult;
import com.panamamatrix.memory.example.FinancialOffHeapExample.FinancialParametersSnapshot;
import org.junit.jupiter.api.Test;

class FinancialOffHeapExampleTest {

    @Test
    void shouldWriteUpdateReadAndReleaseRealFinancialParameters() {
        ExampleExecutionResult result = FinancialOffHeapExample.runExample();

        FinancialParametersSnapshot initial = result.initialSnapshot();
        assertEquals(185.25, initial.stockPrice());
        assertEquals(190.00, initial.strikePrice());
        assertEquals(0.24, initial.volatility());
        assertEquals(0.045, initial.riskFreeRate());
        assertEquals(0.50, initial.timeToMaturity());
        assertEquals(1_000_000, initial.simulationCount());

        FinancialParametersSnapshot updated = result.updatedSnapshot();
        assertEquals(188.40, updated.stockPrice());
        assertEquals(190.00, updated.strikePrice());
        assertEquals(0.265, updated.volatility());
        assertEquals(0.045, updated.riskFreeRate());
        assertEquals(0.50, updated.timeToMaturity());
        assertEquals(2_500_000, updated.simulationCount());

        assertArrayEquals(new double[] {180.0, 185.25, 188.40, 195.0}, result.batchSpotsReadBack());
        assertEquals(48L + 32L, result.totalAllocatedBytes());
        assertEquals(2, result.allocationCount());
        assertTrue(result.closedAfterRelease());
    }
}
