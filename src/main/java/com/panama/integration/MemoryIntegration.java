
package com.panama.integration;

public class MemoryIntegration {

    public interface OffHeapStore {

        void writeDouble(int index, double value);

        double readDouble(int index);

        void close();
    }

    private final OffHeapStore memoryManager;

    public MemoryIntegration(OffHeapStore memoryManager) {
        this.memoryManager = memoryManager;
    }

    public void storeFinancialData(double[] data) {
        for (int i = 0; i < data.length; i++) {
            memoryManager.writeDouble(i, data[i]);
        }
    }

    public double[] readFinancialData(int size) {
        double[] data = new double[size];

        for (int i = 0; i < size; i++) {
            data[i] = memoryManager.readDouble(i);
        }

        return data;
    }

    public void releaseMemory() {
        memoryManager.close();
    }
}
