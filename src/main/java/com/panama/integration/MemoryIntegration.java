
package com.panama.integration;

import org.springframework.stereotype.Service;

import java.util.concurrent.atomic.AtomicLong;

@Service
public class MemoryIntegration implements AutoCloseable {

    public interface OffHeapStore extends AutoCloseable {

        void writeDouble(int index, double value);

        double readDouble(int index);

        default void clear() {
            throw new UnsupportedOperationException(
                    "Clear operation is not supported."
            );
        }

        @Override
        void close();
    }

    private final OffHeapStore store;
    private final int capacity;

    private final AtomicLong totalWrites = new AtomicLong();
    private final AtomicLong totalReads = new AtomicLong();

    private volatile int storedSize;
    private volatile boolean closed;

    public MemoryIntegration(OffHeapStore store, int capacity) {

        if (store == null) {
            throw new IllegalArgumentException(
                    "Off-heap store cannot be null."
            );
        }

        if (capacity <= 0) {
            throw new IllegalArgumentException(
                    "Capacity must be greater than zero."
            );
        }

        this.store = store;
        this.capacity = capacity;
    }

    // Store one double value.
    public synchronized void storeDouble(int index, double value) {

        checkOpen();
        checkIndex(index);
        checkFinite(value);

        store.writeDouble(index, value);

        storedSize = Math.max(storedSize, index + 1);
        totalWrites.incrementAndGet();
    }

    // Read one double value.
    public synchronized double readFinancialData(int index) {

        checkOpen();
        checkIndex(index);

        if (index >= storedSize) {
            throw new IndexOutOfBoundsException(
                    "No stored value exists at index " + index
            );
        }

        double value = store.readDouble(index);

        totalReads.incrementAndGet();

        return value;
    }

    // Store multiple financial values.
    public synchronized void storeFinancialData(double[] values) {

        checkOpen();

        if (values == null) {
            throw new IllegalArgumentException(
                    "Values array cannot be null."
            );
        }

        if (values.length > capacity) {
            throw new IllegalArgumentException(
                    "Input length exceeds off-heap memory capacity."
            );
        }

        // Validate all values before writing.
        for (double value : values) {
            checkFinite(value);
        }

        for (int i = 0; i < values.length; i++) {

            store.writeDouble(i, values[i]);

            totalWrites.incrementAndGet();
        }

        storedSize = values.length;
    }

    // Read multiple financial values.
    public synchronized double[] readFinancialDataArray(int length) {

        checkOpen();

        if (length < 0 || length > storedSize) {
            throw new IllegalArgumentException(
                    "Requested length must be between 0 and "
                            + storedSize
            );
        }

        double[] values = new double[length];

        for (int i = 0; i < length; i++) {

            values[i] = store.readDouble(i);

            totalReads.incrementAndGet();
        }

        return values;
    }

    // Price-oriented aliases.

    public void writePrice(int index, double price) {
        storeDouble(index, price);
    }

    public double readPrice(int index) {
        return readFinancialData(index);
    }

    public void writePrices(double[] prices) {
        storeFinancialData(prices);
    }

    public double[] readPrices(int length) {
        return readFinancialDataArray(length);
    }

    // Clear stored data and statistics.
    public synchronized void clear() {

        checkOpen();

        store.clear();

        storedSize = 0;
        totalWrites.set(0);
        totalReads.set(0);
    }

    // Capacity information.

    public int getCapacity() {
        return capacity;
    }

    public int capacity() {
        return capacity;
    }

    public synchronized int getStoredSize() {
        return storedSize;
    }

    // Memory statistics.

    public long getAllocatedBytes() {
        return (long) capacity * Double.BYTES;
    }

    public long allocatedBytes() {
        return getAllocatedBytes();
    }

    public long getTotalWrites() {
        return totalWrites.get();
    }

    public long getTotalReads() {
        return totalReads.get();
    }

    public synchronized double getMemoryUtilization() {

        return (double) storedSize / capacity * 100.0;
    }

    // Release off-heap memory.
    public synchronized void releaseMemory() {
        close();
    }

    // Validation methods.

    private void checkIndex(int index) {

        if (index < 0 || index >= capacity) {
            throw new IndexOutOfBoundsException(
                    "Index " + index
                            + " is outside capacity " + capacity
            );
        }
    }

    private void checkFinite(double value) {

        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(
                    "Value must be finite."
            );
        }
    }

    private void checkOpen() {

        if (closed) {
            throw new IllegalStateException(
                    "Off-heap memory is closed."
            );
        }
    }

    // Close memory safely.
    @Override
    public synchronized void close() {

        if (!closed) {

            closed = true;

            store.close();
        }
    }
}

