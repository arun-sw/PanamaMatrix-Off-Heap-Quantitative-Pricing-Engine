
package com.panama.integration;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

public class MemoryIntegration implements AutoCloseable {

    // Maximum number of financial values
    private static final int DEFAULT_CAPACITY = 1_000_000;

    // Off-heap storage contract
    public interface OffHeapStore {

        void writeDouble(int index, double value);

        double readDouble(int index);

        void close();
    }

    private final OffHeapStore memoryManager;

    private final int capacity;

    private final AtomicBoolean closed = new AtomicBoolean(false);

    // Number of currently accessible stored values
    private int storedSize = 0;

    // Performance statistics
    private long totalWrites = 0;
    private long totalReads = 0;

    // Default constructor
    public MemoryIntegration(OffHeapStore memoryManager) {
        this(memoryManager, DEFAULT_CAPACITY);
    }

    // Configurable capacity constructor
    public MemoryIntegration(
            OffHeapStore memoryManager,
            int capacity) {

        this.memoryManager = Objects.requireNonNull(
                memoryManager,
                "OffHeapStore cannot be null"
        );

        if (capacity <= 0) {
            throw new IllegalArgumentException(
                    "Capacity must be greater than zero"
            );
        }

        this.capacity = capacity;
    }

    // Store one financial value
    public synchronized void storeDouble(
            int index,
            double value) {

        ensureOpen();
        validateIndex(index);
        validateValue(value);

        memoryManager.writeDouble(index, value);

        storedSize = Math.max(storedSize, index + 1);

        totalWrites++;
    }

    // Read one financial value
    public synchronized double readDouble(int index) {

        ensureOpen();
        validateIndex(index);

        if (index >= storedSize) {
            throw new IllegalStateException(
                    "No financial data stored at index: " + index
            );
        }

        double value = memoryManager.readDouble(index);

        totalReads++;

        return value;
    }

    // Store multiple financial values
    public synchronized void storeFinancialData(double[] data) {

        ensureOpen();

        Objects.requireNonNull(
                data,
                "Financial data cannot be null"
        );

        if (data.length > capacity) {
            throw new IllegalArgumentException(
                    "Financial data exceeds memory capacity"
            );
        }

        // Validate before writing
        for (double value : data) {
            validateValue(value);
        }

        for (int i = 0; i < data.length; i++) {

            memoryManager.writeDouble(i, data[i]);

            totalWrites++;
        }

        storedSize = data.length;
    }

    // Read multiple financial values
    public synchronized double[] readFinancialData(int size) {

        ensureOpen();

        if (size < 0 || size > storedSize) {
            throw new IllegalArgumentException(
                    "Requested size exceeds stored financial data"
            );
        }

        double[] data = new double[size];

        for (int i = 0; i < size; i++) {

            data[i] = memoryManager.readDouble(i);

            totalReads++;
        }

        return data;
    }

    // Get total capacity
    public int getCapacity() {

        return capacity;
    }

    // Get currently accessible data count
    public synchronized int getStoredSize() {

        ensureOpen();

        return storedSize;
    }

    // Get allocated memory requirement in bytes
    public long getAllocatedBytes() {

        return Math.multiplyExact(
                (long) capacity,
                Double.BYTES
        );
    }

    // Get write operations count
    public synchronized long getTotalWrites() {

        ensureOpen();

        return totalWrites;
    }

    // Get read operations count
    public synchronized long getTotalReads() {

        ensureOpen();

        return totalReads;
    }

    // Get memory utilization percentage
    public synchronized double getMemoryUtilization() {

        ensureOpen();

        return (storedSize * 100.0) / capacity;
    }

    // Release native memory safely
    public synchronized void releaseMemory() {

        close();
    }

    // Validate array index
    private void validateIndex(int index) {

        if (index < 0 || index >= capacity) {
            throw new IndexOutOfBoundsException(
                    "Invalid memory index: " + index
            );
        }
    }

    // Validate financial values
    private void validateValue(double value) {

        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(
                    "Financial value must be finite"
            );
        }
    }

    // Check memory state
    private void ensureOpen() {

        if (closed.get()) {
            throw new IllegalStateException(
                    "Memory integration is already closed"
            );
        }
    }

    // Close and release memory
    @Override
    public synchronized void close() {

        if (closed.compareAndSet(false, true)) {

            memoryManager.close();

            storedSize = 0;
        }
    }
}
