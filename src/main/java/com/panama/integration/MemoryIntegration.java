<<<<<<< HEAD

package com.panama.integration;

public class MemoryIntegration {

=======
package com.panama.integration;

// wait for person 1


public class MemoryIntegration {

    // Contract for Person 1's Off-Heap Memory Manager
>>>>>>> e2c5bf3c75f71c65bdf1abe22000bf4f103ec431
    public interface OffHeapStore {

        void writeDouble(int index, double value);

        double readDouble(int index);

        void close();
    }

    private final OffHeapStore memoryManager;

    public MemoryIntegration(OffHeapStore memoryManager) {
        this.memoryManager = memoryManager;
    }

<<<<<<< HEAD
    public void storeFinancialData(double[] data) {
=======
    // Store financial data in native memory
    public void storeFinancialData(double[] data) {

>>>>>>> e2c5bf3c75f71c65bdf1abe22000bf4f103ec431
        for (int i = 0; i < data.length; i++) {
            memoryManager.writeDouble(i, data[i]);
        }
    }

<<<<<<< HEAD
    public double[] readFinancialData(int size) {
=======
    // Retrieve financial data
    public double[] readFinancialData(int size) {

>>>>>>> e2c5bf3c75f71c65bdf1abe22000bf4f103ec431
        double[] data = new double[size];

        for (int i = 0; i < size; i++) {
            data[i] = memoryManager.readDouble(i);
        }

        return data;
    }

<<<<<<< HEAD
    public void releaseMemory() {
        memoryManager.close();
    }
}
=======
    // Release allocated memory
    public void releaseMemory() {
        memoryManager.close();
    }
}
>>>>>>> e2c5bf3c75f71c65bdf1abe22000bf4f103ec431
