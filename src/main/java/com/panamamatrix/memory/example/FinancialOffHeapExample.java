package com.panamamatrix.memory.example;

import com.panamamatrix.memory.OffHeapMemoryManager;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;

/**
 * Demonstrates how downstream PanamaMatrix modules (such as Black-Scholes, Monte Carlo, and
 * Vector API kernels) use {@link OffHeapMemoryManager} to allocate native memory, store and
 * update quantitative financial parameters, retrieve them without heap object allocation in
 * the storage layer, and deterministically release native memory.
 */
public final class FinancialOffHeapExample {

    /**
     * Byte offsets for a compact, naturally aligned native option-parameter record.
     * Placing 8-byte {@code double} fields before the 4-byte {@code int} field avoids
     * interior alignment padding.
     */
    public static final long OFFSET_STOCK_PRICE = 0L;
    public static final long OFFSET_STRIKE_PRICE = 8L;
    public static final long OFFSET_VOLATILITY = 16L;
    public static final long OFFSET_RISK_FREE_RATE = 24L;
    public static final long OFFSET_TIME_TO_MATURITY = 32L;
    public static final long OFFSET_SIMULATION_COUNT = 40L;
    public static final long OPTION_PARAMS_BYTE_SIZE =
            OffHeapMemoryManager.alignUp(
                    OFFSET_SIMULATION_COUNT + ValueLayout.JAVA_INT.byteSize(),
                    OffHeapMemoryManager.DEFAULT_ALIGNMENT);

    private FinancialOffHeapExample() {
        // Utility / example entry point
    }

    /**
     * Immutable snapshot of financial parameters read directly back from off-heap memory.
     */
    public record FinancialParametersSnapshot(
            double stockPrice,
            double strikePrice,
            double volatility,
            double riskFreeRate,
            double timeToMaturity,
            int simulationCount) {
    }

    /**
     * Result of executing the off-heap financial storage workflow, capturing initial and updated
     * values actually read from native memory alongside allocation lifecycle diagnostics.
     */
    public record ExampleExecutionResult(
            FinancialParametersSnapshot initialSnapshot,
            FinancialParametersSnapshot updatedSnapshot,
            double[] batchSpotsReadBack,
            long totalAllocatedBytes,
            int allocationCount,
            boolean closedAfterRelease) {
    }

    /**
     * Executes the end-to-end native memory workflow using realistic market data:
     * <ol>
     *   <li>Allocates a native parameter segment and writes option parameters.</li>
     *   <li>Reads the stored parameters back from native memory.</li>
     *   <li>Updates spot price, volatility, and simulation count in-place.</li>
     *   <li>Allocates a 64-byte cache-line-aligned double buffer (for downstream SIMD/Monte Carlo
     *       modules) and verifies bulk native writes/reads.</li>
     *   <li>Releases all native memory via try-with-resources.</li>
     * </ol>
     *
     * @return verified values read back from native memory and lifecycle status
     */
    public static ExampleExecutionResult runExample() {
        final double initialStockPrice = 185.25;
        final double strikePrice = 190.00;
        final double initialVolatility = 0.24;
        final double riskFreeRate = 0.045;
        final double timeToMaturity = 0.50;
        final int initialSimulationCount = 1_000_000;

        final FinancialParametersSnapshot initialReadBack;
        final FinancialParametersSnapshot updatedReadBack;
        final double[] batchSpotsReadBack;
        final long allocatedBytes;
        final int allocations;
        final OffHeapMemoryManager managerRef;

        try (OffHeapMemoryManager memoryManager =
                OffHeapMemoryManager.confined(OPTION_PARAMS_BYTE_SIZE)) {
            managerRef = memoryManager;

            // 1. Write financial parameters into native memory.
            MemorySegment paramSegment = memoryManager.getPrimarySegment();
            memoryManager.writeDouble(paramSegment, OFFSET_STOCK_PRICE, initialStockPrice);
            memoryManager.writeDouble(paramSegment, OFFSET_STRIKE_PRICE, strikePrice);
            memoryManager.writeDouble(paramSegment, OFFSET_VOLATILITY, initialVolatility);
            memoryManager.writeDouble(paramSegment, OFFSET_RISK_FREE_RATE, riskFreeRate);
            memoryManager.writeDouble(paramSegment, OFFSET_TIME_TO_MATURITY, timeToMaturity);
            memoryManager.writeInt(paramSegment, OFFSET_SIMULATION_COUNT, initialSimulationCount);

            // 2. Read values directly back from native memory.
            initialReadBack = readSnapshot(memoryManager, paramSegment);

            // 3. Update selected market parameters in-place at their native offsets.
            memoryManager.updateDouble(paramSegment, OFFSET_STOCK_PRICE, 188.40);
            memoryManager.updateDouble(paramSegment, OFFSET_VOLATILITY, 0.265);
            memoryManager.updateInt(paramSegment, OFFSET_SIMULATION_COUNT, 2_500_000);

            updatedReadBack = readSnapshot(memoryManager, paramSegment);

            // 4. Allocate a 64-byte aligned native double buffer (usable by Vector API / Monte Carlo).
            double[] multiStrikeSpots = {180.0, 185.25, 188.40, 195.0};
            MemorySegment vectorReadyBuffer = memoryManager.allocateDoubles(
                    multiStrikeSpots.length, OffHeapMemoryManager.CACHE_LINE_ALIGNMENT);
            memoryManager.writeDoubles(vectorReadyBuffer, 0L, multiStrikeSpots);

            batchSpotsReadBack = new double[multiStrikeSpots.length];
            memoryManager.readDoubles(vectorReadyBuffer, 0L, batchSpotsReadBack);

            allocatedBytes = memoryManager.getTotalAllocatedBytes();
            allocations = memoryManager.getAllocationCount();
        }

        // 5. After try-with-resources exits, native memory has been deterministically released.
        boolean closedAfterRelease = managerRef.isClosed();

        return new ExampleExecutionResult(
                initialReadBack,
                updatedReadBack,
                batchSpotsReadBack,
                allocatedBytes,
                allocations,
                closedAfterRelease);
    }

    private static FinancialParametersSnapshot readSnapshot(
            OffHeapMemoryManager memoryManager, MemorySegment paramSegment) {
        return new FinancialParametersSnapshot(
                memoryManager.readDouble(paramSegment, OFFSET_STOCK_PRICE),
                memoryManager.readDouble(paramSegment, OFFSET_STRIKE_PRICE),
                memoryManager.readDouble(paramSegment, OFFSET_VOLATILITY),
                memoryManager.readDouble(paramSegment, OFFSET_RISK_FREE_RATE),
                memoryManager.readDouble(paramSegment, OFFSET_TIME_TO_MATURITY),
                memoryManager.readInt(paramSegment, OFFSET_SIMULATION_COUNT));
    }

    /**
     * Runs the example and prints the values retrieved from native memory.
     *
     * @param args unused CLI arguments
     */
    public static void main(String[] args) {
        ExampleExecutionResult result = runExample();
        System.out.println("=== PanamaMatrix Off-Heap Financial Data Example ===");
        System.out.println("Initial native snapshot : " + result.initialSnapshot());
        System.out.println("Updated native snapshot : " + result.updatedSnapshot());
        System.out.printf("Batch spots read back   : [%.2f, %.2f, %.2f, %.2f]%n",
                result.batchSpotsReadBack()[0],
                result.batchSpotsReadBack()[1],
                result.batchSpotsReadBack()[2],
                result.batchSpotsReadBack()[3]);
        System.out.println("Total allocated bytes   : " + result.totalAllocatedBytes());
        System.out.println("Allocation count        : " + result.allocationCount());
        System.out.println("Released (closed)       : " + result.closedAfterRelease());
    }
}
