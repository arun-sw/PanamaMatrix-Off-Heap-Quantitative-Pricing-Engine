package com.panama.integration;

// wait for person 1


public class MemoryIntegration {

    // Contract for Person 1's Off-Heap Memory Manager
    public interface OffHeapStore {

        void writeDouble(int index, double value);

        double readDouble(int index);

        void close();
    }

    private final OffHeapStore memoryManager;

    public MemoryIntegration(OffHeapStore memoryManager) {
        this.memoryManager = memoryManager;
    }

    // Store financial data in native memory
    public void storeFinancialData(double[] data) {

        for (int i = 0; i < data.length; i++) {
            memoryManager.writeDouble(i, data[i]);
        }
    }

    // Retrieve financial data
    public double[] readFinancialData(int size) {

        double[] data = new double[size];

        for (int i = 0; i < size; i++) {
            data[i] = memoryManager.readDouble(i);
        }

        return data;
    }

    // Release allocated memory
    public void releaseMemory() {
        memoryManager.close();
    }
}