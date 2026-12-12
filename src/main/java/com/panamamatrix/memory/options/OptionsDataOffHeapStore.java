package com.panamamatrix.memory.options;

import com.panamamatrix.memory.OffHeapMemoryManager;
import com.panamamatrix.memory.OffHeapMemoryManager.AllocationScope;
import java.lang.foreign.MemorySegment;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Reusable off-heap columnar (Struct-of-Arrays) storage for option contract inputs, calculated
 * option prices, and Greeks ({@code CALL} and {@code PUT}) backed by {@link OffHeapMemoryManager}.
 *
 * <p>This store does not implement Black-Scholes, Monte Carlo, or Greeks formulas. Instead, it
 * allocates 64-byte cache-line aligned native {@link MemorySegment} columns so Person 2 (pricing
 * engines) and Person 3 (Vector API SIMD kernels) can read contract inputs and write computed
 * prices/Greeks directly in native memory.
 *
 * <h2>Thread-Safety</h2>
 * <ul>
 *   <li>When backed by {@link AllocationScope#CONFINED}, all accesses must occur on the owning
 *       thread.</li>
 *   <li>When backed by {@link AllocationScope#SHARED}, concurrent reads/writes across threads are
 *       safe only on disjoint slot indices.</li>
 * </ul>
 */
public final class OptionsDataOffHeapStore implements AutoCloseable {

    private final OffHeapMemoryManager memoryManager;
    private final boolean ownsMemoryManager;
    private final int capacity;
    private final AtomicBoolean closed = new AtomicBoolean(false);

    private final MemorySegment optionTypesSegment;
    private final MemorySegment underlyingPricesSegment;
    private final MemorySegment strikePricesSegment;
    private final MemorySegment volatilitiesSegment;
    private final MemorySegment riskFreeRatesSegment;
    private final MemorySegment timesToMaturitySegment;
    private final MemorySegment optionPricesSegment;
    private final MemorySegment deltasSegment;
    private final MemorySegment gammasSegment;
    private final MemorySegment vegasSegment;
    private final MemorySegment thetasSegment;
    private final MemorySegment rhosSegment;

    /**
     * Creates an options store borrowing an existing {@link OffHeapMemoryManager}.
     * Closing this store detaches the store without closing the borrowed {@code memoryManager}.
     *
     * @param memoryManager active off-heap memory manager
     * @param capacity      maximum number of option records; must be positive
     */
    public OptionsDataOffHeapStore(OffHeapMemoryManager memoryManager, int capacity) {
        this(memoryManager, capacity, false);
    }

    private OptionsDataOffHeapStore(
            OffHeapMemoryManager memoryManager, int capacity, boolean ownsMemoryManager) {
        this.memoryManager = Objects.requireNonNull(memoryManager, "OffHeapMemoryManager must not be null");
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be positive, got: " + capacity);
        }
        this.capacity = capacity;
        this.ownsMemoryManager = ownsMemoryManager;

        try {
            long align = OffHeapMemoryManager.CACHE_LINE_ALIGNMENT;
            this.optionTypesSegment = memoryManager.allocateInts(capacity, align);
            this.underlyingPricesSegment = memoryManager.allocateDoubles(capacity, align);
            this.strikePricesSegment = memoryManager.allocateDoubles(capacity, align);
            this.volatilitiesSegment = memoryManager.allocateDoubles(capacity, align);
            this.riskFreeRatesSegment = memoryManager.allocateDoubles(capacity, align);
            this.timesToMaturitySegment = memoryManager.allocateDoubles(capacity, align);
            this.optionPricesSegment = memoryManager.allocateDoubles(capacity, align);
            this.deltasSegment = memoryManager.allocateDoubles(capacity, align);
            this.gammasSegment = memoryManager.allocateDoubles(capacity, align);
            this.vegasSegment = memoryManager.allocateDoubles(capacity, align);
            this.thetasSegment = memoryManager.allocateDoubles(capacity, align);
            this.rhosSegment = memoryManager.allocateDoubles(capacity, align);
        } catch (RuntimeException e) {
            if (ownsMemoryManager) {
                memoryManager.close();
            }
            this.closed.set(true);
            throw e;
        }
    }

    /**
     * Creates a confined {@code OptionsDataOffHeapStore} owning its own {@link OffHeapMemoryManager}.
     */
    public static OptionsDataOffHeapStore create(int capacity) {
        return create(AllocationScope.CONFINED, capacity);
    }

    /**
     * Creates an {@code OptionsDataOffHeapStore} with the given {@link AllocationScope} and owning
     * its own {@link OffHeapMemoryManager}.
     */
    public static OptionsDataOffHeapStore create(AllocationScope scope, int capacity) {
        Objects.requireNonNull(scope, "AllocationScope must not be null");
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be positive, got: " + capacity);
        }
        OffHeapMemoryManager manager = new OffHeapMemoryManager(scope);
        try {
            return new OptionsDataOffHeapStore(manager, capacity, true);
        } catch (RuntimeException e) {
            manager.close();
            throw e;
        }
    }

    // -------------------------------------------------------------------------
    // Indexed single-record operations
    // -------------------------------------------------------------------------

    /**
     * Writes all contract input and output fields of {@code record} to slot {@code index}.
     */
    public void writeRecord(int index, OptionDataRecord record) {
        Objects.requireNonNull(record, "OptionDataRecord must not be null");
        ensureOpen();
        validateIndex(index);

        memoryManager.writeIntAtIndex(optionTypesSegment, index, record.optionType().code());
        memoryManager.writeDoubleAtIndex(underlyingPricesSegment, index, record.underlyingPrice());
        memoryManager.writeDoubleAtIndex(strikePricesSegment, index, record.strikePrice());
        memoryManager.writeDoubleAtIndex(volatilitiesSegment, index, record.volatility());
        memoryManager.writeDoubleAtIndex(riskFreeRatesSegment, index, record.riskFreeRate());
        memoryManager.writeDoubleAtIndex(timesToMaturitySegment, index, record.timeToMaturity());
        memoryManager.writeDoubleAtIndex(optionPricesSegment, index, record.optionPrice());
        memoryManager.writeDoubleAtIndex(deltasSegment, index, record.delta());
        memoryManager.writeDoubleAtIndex(gammasSegment, index, record.gamma());
        memoryManager.writeDoubleAtIndex(vegasSegment, index, record.vega());
        memoryManager.writeDoubleAtIndex(thetasSegment, index, record.theta());
        memoryManager.writeDoubleAtIndex(rhosSegment, index, record.rho());
    }

    /**
     * Writes contract input parameters at slot {@code index} without overwriting existing price
     * or Greeks slots.
     */
    public void writeContractInputs(
            int index,
            OptionType optionType,
            double underlyingPrice,
            double strikePrice,
            double volatility,
            double riskFreeRate,
            double timeToMaturity) {
        Objects.requireNonNull(optionType, "OptionType must not be null");
        OptionDataRecord.validateInputs(
                underlyingPrice, strikePrice, volatility, riskFreeRate, timeToMaturity);
        ensureOpen();
        validateIndex(index);

        memoryManager.writeIntAtIndex(optionTypesSegment, index, optionType.code());
        memoryManager.writeDoubleAtIndex(underlyingPricesSegment, index, underlyingPrice);
        memoryManager.writeDoubleAtIndex(strikePricesSegment, index, strikePrice);
        memoryManager.writeDoubleAtIndex(volatilitiesSegment, index, volatility);
        memoryManager.writeDoubleAtIndex(riskFreeRatesSegment, index, riskFreeRate);
        memoryManager.writeDoubleAtIndex(timesToMaturitySegment, index, timeToMaturity);
    }

    /**
     * Writes computed option price and Greeks at slot {@code index}.
     */
    public void writePricingResults(
            int index,
            double optionPrice,
            double delta,
            double gamma,
            double vega,
            double theta,
            double rho) {
        OptionDataRecord.validateOutputs(optionPrice, delta, gamma, vega, theta, rho);
        ensureOpen();
        validateIndex(index);

        memoryManager.writeDoubleAtIndex(optionPricesSegment, index, optionPrice);
        memoryManager.writeDoubleAtIndex(deltasSegment, index, delta);
        memoryManager.writeDoubleAtIndex(gammasSegment, index, gamma);
        memoryManager.writeDoubleAtIndex(vegasSegment, index, vega);
        memoryManager.writeDoubleAtIndex(thetasSegment, index, theta);
        memoryManager.writeDoubleAtIndex(rhosSegment, index, rho);
    }

    /**
     * Reads the complete option contract and calculated pricing/Greeks fields at slot {@code index}.
     */
    public OptionDataRecord readRecord(int index) {
        ensureOpen();
        validateIndex(index);
        return new OptionDataRecord(
                OptionType.fromCode(memoryManager.readIntAtIndex(optionTypesSegment, index)),
                memoryManager.readDoubleAtIndex(underlyingPricesSegment, index),
                memoryManager.readDoubleAtIndex(strikePricesSegment, index),
                memoryManager.readDoubleAtIndex(volatilitiesSegment, index),
                memoryManager.readDoubleAtIndex(riskFreeRatesSegment, index),
                memoryManager.readDoubleAtIndex(timesToMaturitySegment, index),
                memoryManager.readDoubleAtIndex(optionPricesSegment, index),
                memoryManager.readDoubleAtIndex(deltasSegment, index),
                memoryManager.readDoubleAtIndex(gammasSegment, index),
                memoryManager.readDoubleAtIndex(vegasSegment, index),
                memoryManager.readDoubleAtIndex(thetasSegment, index),
                memoryManager.readDoubleAtIndex(rhosSegment, index));
    }

    public OptionType readOptionType(int index) {
        ensureOpen();
        validateIndex(index);
        return OptionType.fromCode(memoryManager.readIntAtIndex(optionTypesSegment, index));
    }

    public double readUnderlyingPrice(int index) {
        ensureOpen();
        validateIndex(index);
        return memoryManager.readDoubleAtIndex(underlyingPricesSegment, index);
    }

    public double readStrikePrice(int index) {
        ensureOpen();
        validateIndex(index);
        return memoryManager.readDoubleAtIndex(strikePricesSegment, index);
    }

    public double readVolatility(int index) {
        ensureOpen();
        validateIndex(index);
        return memoryManager.readDoubleAtIndex(volatilitiesSegment, index);
    }

    public double readRiskFreeRate(int index) {
        ensureOpen();
        validateIndex(index);
        return memoryManager.readDoubleAtIndex(riskFreeRatesSegment, index);
    }

    public double readTimeToMaturity(int index) {
        ensureOpen();
        validateIndex(index);
        return memoryManager.readDoubleAtIndex(timesToMaturitySegment, index);
    }

    public double readOptionPrice(int index) {
        ensureOpen();
        validateIndex(index);
        return memoryManager.readDoubleAtIndex(optionPricesSegment, index);
    }

    public double readDelta(int index) {
        ensureOpen();
        validateIndex(index);
        return memoryManager.readDoubleAtIndex(deltasSegment, index);
    }

    public double readGamma(int index) {
        ensureOpen();
        validateIndex(index);
        return memoryManager.readDoubleAtIndex(gammasSegment, index);
    }

    public double readVega(int index) {
        ensureOpen();
        validateIndex(index);
        return memoryManager.readDoubleAtIndex(vegasSegment, index);
    }

    public double readTheta(int index) {
        ensureOpen();
        validateIndex(index);
        return memoryManager.readDoubleAtIndex(thetasSegment, index);
    }

    public double readRho(int index) {
        ensureOpen();
        validateIndex(index);
        return memoryManager.readDoubleAtIndex(rhosSegment, index);
    }

    // -------------------------------------------------------------------------
    // Batch operations
    // -------------------------------------------------------------------------

    /**
     * Writes a batch of {@link OptionDataRecord} entries starting at {@code startIndex}.
     * Validates range and records before mutating native memory.
     */
    public void writeBatch(int startIndex, List<OptionDataRecord> records) {
        Objects.requireNonNull(records, "Records list must not be null");
        ensureOpen();
        int count = records.size();
        validateBatchRange(startIndex, count);
        if (count == 0) {
            return;
        }

        int[] types = new int[count];
        double[] spots = new double[count];
        double[] strikes = new double[count];
        double[] vols = new double[count];
        double[] rates = new double[count];
        double[] maturities = new double[count];
        double[] prices = new double[count];
        double[] deltas = new double[count];
        double[] gammas = new double[count];
        double[] vegas = new double[count];
        double[] thetas = new double[count];
        double[] rhos = new double[count];

        for (int i = 0; i < count; i++) {
            OptionDataRecord rec = Objects.requireNonNull(records.get(i), "Option record must not be null");
            types[i] = rec.optionType().code();
            spots[i] = rec.underlyingPrice();
            strikes[i] = rec.strikePrice();
            vols[i] = rec.volatility();
            rates[i] = rec.riskFreeRate();
            maturities[i] = rec.timeToMaturity();
            prices[i] = rec.optionPrice();
            deltas[i] = rec.delta();
            gammas[i] = rec.gamma();
            vegas[i] = rec.vega();
            thetas[i] = rec.theta();
            rhos[i] = rec.rho();
        }

        long intOffset = (long) startIndex * Integer.BYTES;
        long doubleOffset = (long) startIndex * Double.BYTES;

        memoryManager.writeInts(optionTypesSegment, intOffset, types, 0, count);
        memoryManager.writeDoubles(underlyingPricesSegment, doubleOffset, spots, 0, count);
        memoryManager.writeDoubles(strikePricesSegment, doubleOffset, strikes, 0, count);
        memoryManager.writeDoubles(volatilitiesSegment, doubleOffset, vols, 0, count);
        memoryManager.writeDoubles(riskFreeRatesSegment, doubleOffset, rates, 0, count);
        memoryManager.writeDoubles(timesToMaturitySegment, doubleOffset, maturities, 0, count);
        memoryManager.writeDoubles(optionPricesSegment, doubleOffset, prices, 0, count);
        memoryManager.writeDoubles(deltasSegment, doubleOffset, deltas, 0, count);
        memoryManager.writeDoubles(gammasSegment, doubleOffset, gammas, 0, count);
        memoryManager.writeDoubles(vegasSegment, doubleOffset, vegas, 0, count);
        memoryManager.writeDoubles(thetasSegment, doubleOffset, thetas, 0, count);
        memoryManager.writeDoubles(rhosSegment, doubleOffset, rhos, 0, count);
    }

    /**
     * Bulk-writes computed pricing results and Greeks starting at {@code startIndex}.
     */
    public void writePricingResultsBatch(
            int startIndex,
            double[] optionPrices,
            double[] deltas,
            double[] gammas,
            double[] vegas,
            double[] thetas,
            double[] rhos) {
        Objects.requireNonNull(optionPrices, "optionPrices must not be null");
        Objects.requireNonNull(deltas, "deltas must not be null");
        Objects.requireNonNull(gammas, "gammas must not be null");
        Objects.requireNonNull(vegas, "vegas must not be null");
        Objects.requireNonNull(thetas, "thetas must not be null");
        Objects.requireNonNull(rhos, "rhos must not be null");
        ensureOpen();

        int count = optionPrices.length;
        if (deltas.length != count
                || gammas.length != count
                || vegas.length != count
                || thetas.length != count
                || rhos.length != count) {
            throw new IllegalArgumentException("All pricing output arrays must have identical length");
        }
        validateBatchRange(startIndex, count);
        if (count == 0) {
            return;
        }

        for (int i = 0; i < count; i++) {
            OptionDataRecord.validateOutputs(
                    optionPrices[i], deltas[i], gammas[i], vegas[i], thetas[i], rhos[i]);
        }

        long doubleOffset = (long) startIndex * Double.BYTES;
        memoryManager.writeDoubles(optionPricesSegment, doubleOffset, optionPrices, 0, count);
        memoryManager.writeDoubles(deltasSegment, doubleOffset, deltas, 0, count);
        memoryManager.writeDoubles(gammasSegment, doubleOffset, gammas, 0, count);
        memoryManager.writeDoubles(vegasSegment, doubleOffset, vegas, 0, count);
        memoryManager.writeDoubles(thetasSegment, doubleOffset, thetas, 0, count);
        memoryManager.writeDoubles(rhosSegment, doubleOffset, rhos, 0, count);
    }

    /**
     * Reads {@code count} consecutive option records starting at {@code startIndex}.
     */
    public List<OptionDataRecord> readBatch(int startIndex, int count) {
        ensureOpen();
        validateBatchRange(startIndex, count);
        if (count == 0) {
            return List.of();
        }

        int[] types = new int[count];
        double[] spots = new double[count];
        double[] strikes = new double[count];
        double[] vols = new double[count];
        double[] rates = new double[count];
        double[] maturities = new double[count];
        double[] prices = new double[count];
        double[] deltas = new double[count];
        double[] gammas = new double[count];
        double[] vegas = new double[count];
        double[] thetas = new double[count];
        double[] rhos = new double[count];

        long intOffset = (long) startIndex * Integer.BYTES;
        long doubleOffset = (long) startIndex * Double.BYTES;

        memoryManager.readInts(optionTypesSegment, intOffset, types, 0, count);
        memoryManager.readDoubles(underlyingPricesSegment, doubleOffset, spots, 0, count);
        memoryManager.readDoubles(strikePricesSegment, doubleOffset, strikes, 0, count);
        memoryManager.readDoubles(volatilitiesSegment, doubleOffset, vols, 0, count);
        memoryManager.readDoubles(riskFreeRatesSegment, doubleOffset, rates, 0, count);
        memoryManager.readDoubles(timesToMaturitySegment, doubleOffset, maturities, 0, count);
        memoryManager.readDoubles(optionPricesSegment, doubleOffset, prices, 0, count);
        memoryManager.readDoubles(deltasSegment, doubleOffset, deltas, 0, count);
        memoryManager.readDoubles(gammasSegment, doubleOffset, gammas, 0, count);
        memoryManager.readDoubles(vegasSegment, doubleOffset, vegas, 0, count);
        memoryManager.readDoubles(thetasSegment, doubleOffset, thetas, 0, count);
        memoryManager.readDoubles(rhosSegment, doubleOffset, rhos, 0, count);

        List<OptionDataRecord> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            result.add(new OptionDataRecord(
                    OptionType.fromCode(types[i]),
                    spots[i],
                    strikes[i],
                    vols[i],
                    rates[i],
                    maturities[i],
                    prices[i],
                    deltas[i],
                    gammas[i],
                    vegas[i],
                    thetas[i],
                    rhos[i]));
        }
        return result;
    }

    // -------------------------------------------------------------------------
    // Zero-copy native column segment accessors (Vector API / Pricing modules)
    // -------------------------------------------------------------------------

    public MemorySegment optionTypesSegment() {
        ensureOpen();
        return optionTypesSegment;
    }

    public MemorySegment underlyingPricesSegment() {
        ensureOpen();
        return underlyingPricesSegment;
    }

    public MemorySegment strikePricesSegment() {
        ensureOpen();
        return strikePricesSegment;
    }

    public MemorySegment volatilitiesSegment() {
        ensureOpen();
        return volatilitiesSegment;
    }

    public MemorySegment riskFreeRatesSegment() {
        ensureOpen();
        return riskFreeRatesSegment;
    }

    public MemorySegment timesToMaturitySegment() {
        ensureOpen();
        return timesToMaturitySegment;
    }

    public MemorySegment optionPricesSegment() {
        ensureOpen();
        return optionPricesSegment;
    }

    public MemorySegment deltasSegment() {
        ensureOpen();
        return deltasSegment;
    }

    public MemorySegment gammasSegment() {
        ensureOpen();
        return gammasSegment;
    }

    public MemorySegment vegasSegment() {
        ensureOpen();
        return vegasSegment;
    }

    public MemorySegment thetasSegment() {
        ensureOpen();
        return thetasSegment;
    }

    public MemorySegment rhosSegment() {
        ensureOpen();
        return rhosSegment;
    }

    public OffHeapMemoryManager getMemoryManager() {
        return memoryManager;
    }

    public int getCapacity() {
        return capacity;
    }

    public boolean isClosed() {
        return closed.get() || memoryManager.isClosed();
    }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true) && ownsMemoryManager) {
            memoryManager.close();
        }
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    private void ensureOpen() {
        if (isClosed()) {
            throw new IllegalStateException("OptionsDataOffHeapStore is closed.");
        }
    }

    private void validateIndex(int index) {
        if (index < 0 || index >= capacity) {
            throw new IndexOutOfBoundsException(
                    "Option slot index " + index + " out of bounds for capacity " + capacity);
        }
    }

    private void validateBatchRange(int startIndex, int count) {
        if (count < 0) {
            throw new IllegalArgumentException("Batch count must be non-negative, got: " + count);
        }
        if (startIndex < 0 || count > capacity - startIndex) {
            throw new IndexOutOfBoundsException(
                    "Batch range [startIndex=" + startIndex + ", count=" + count
                            + "] exceeds store capacity " + capacity);
        }
    }
}
