package com.panamamatrix.memory.options;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.panamamatrix.memory.OffHeapMemoryManager;
import java.util.List;
import org.junit.jupiter.api.Test;

class OptionsDataOffHeapStoreTest {

    @Test
    void shouldStoreAndReadCallAndPutOptionRecordsWithGreeks() {
        try (OptionsDataOffHeapStore store = OptionsDataOffHeapStore.create(8)) {
            OptionDataRecord call = new OptionDataRecord(
                    OptionType.CALL, 2850.0, 2900.0, 0.22, 0.065, 0.25,
                    108.45, 0.482, 0.0012, 5.45, -185.20, 3.12);
            OptionDataRecord put = new OptionDataRecord(
                    OptionType.PUT, 2850.0, 2800.0, 0.24, 0.065, 0.25,
                    82.10, -0.415, 0.0011, 5.30, -142.80, -2.95);

            store.writeRecord(0, call);
            store.writeRecord(1, put);

            assertEquals(call, store.readRecord(0));
            assertEquals(put, store.readRecord(1));
            assertEquals(OptionType.CALL, store.readOptionType(0));
            assertEquals(OptionType.PUT, store.readOptionType(1));
            assertEquals(2850.0, store.readUnderlyingPrice(0));
            assertEquals(2800.0, store.readStrikePrice(1));
            assertEquals(-0.415, store.readDelta(1));
            assertEquals(-2.95, store.readRho(1));
        }
    }

    @Test
    void shouldWriteContractInputsFirstAndPopulatePricingResultsSeparately() {
        try (OptionsDataOffHeapStore store = OptionsDataOffHeapStore.create(4)) {
            store.writeContractInputs(0, OptionType.CALL, 185.25, 190.0, 0.24, 0.045, 0.50);
            store.writePricingResults(0, 10.85, 0.491, 0.0124, 51.2, -11.8, 39.4);

            OptionDataRecord readBack = store.readRecord(0);
            assertEquals(OptionType.CALL, readBack.optionType());
            assertEquals(185.25, readBack.underlyingPrice());
            assertEquals(190.0, readBack.strikePrice());
            assertEquals(0.24, readBack.volatility());
            assertEquals(0.045, readBack.riskFreeRate());
            assertEquals(0.50, readBack.timeToMaturity());
            assertEquals(10.85, readBack.optionPrice());
            assertEquals(0.491, readBack.delta());
            assertEquals(0.0124, readBack.gamma());
            assertEquals(51.2, readBack.vega());
            assertEquals(-11.8, readBack.theta());
            assertEquals(39.4, readBack.rho());
        }
    }

    @Test
    void shouldSupportBatchOptionWritesAndPricingResultUpdates() {
        try (OptionsDataOffHeapStore store = OptionsDataOffHeapStore.create(4)) {
            List<OptionDataRecord> batch = List.of(
                    OptionDataRecord.unpriced(OptionType.CALL, 100.0, 100.0, 0.20, 0.05, 1.0),
                    OptionDataRecord.unpriced(OptionType.PUT, 100.0, 105.0, 0.25, 0.05, 1.0));
            store.writeBatch(1, batch);

            store.writePricingResultsBatch(
                    1,
                    new double[] {10.45, 9.80},
                    new double[] {0.636, -0.49},
                    new double[] {0.018, 0.015},
                    new double[] {37.5, 39.8},
                    new double[] {-6.4, -4.9},
                    new double[] {53.2, -51.7});

            List<OptionDataRecord> readBack = store.readBatch(1, 2);
            assertEquals(2, readBack.size());
            assertEquals(10.45, readBack.get(0).optionPrice());
            assertEquals(-0.49, readBack.get(1).delta());
            assertEquals(-51.7, readBack.get(1).rho());
        }
    }

    @Test
    void shouldValidateOptionInputsBoundsAndLifecycle() {
        assertThrows(IllegalArgumentException.class, () -> OptionsDataOffHeapStore.create(0));
        assertThrows(NullPointerException.class, () -> new OptionsDataOffHeapStore(null, 4));
        assertThrows(IllegalArgumentException.class, () -> OptionType.fromCode(99));

        assertThrows(IllegalArgumentException.class,
                () -> OptionDataRecord.unpriced(OptionType.CALL, -10.0, 100.0, 0.2, 0.05, 1.0));
        assertThrows(IllegalArgumentException.class,
                () -> OptionDataRecord.unpriced(OptionType.CALL, 100.0, 100.0, Double.POSITIVE_INFINITY, 0.05, 1.0));

        try (OffHeapMemoryManager manager = OffHeapMemoryManager.confined()) {
            OptionsDataOffHeapStore store = new OptionsDataOffHeapStore(manager, 2);
            assertThrows(IndexOutOfBoundsException.class, () -> store.readRecord(-1));
            assertThrows(IndexOutOfBoundsException.class, () -> store.readRecord(2));
            assertThrows(IndexOutOfBoundsException.class,
                    () -> store.writeBatch(1, List.of(
                            OptionDataRecord.unpriced(OptionType.CALL, 100.0, 100.0, 0.2, 0.05, 1.0),
                            OptionDataRecord.unpriced(OptionType.PUT, 100.0, 100.0, 0.2, 0.05, 1.0))));

            store.close();
            assertTrue(store.isClosed());
            assertFalse(manager.isClosed());
            assertDoesNotThrow(store::close);
            assertThrows(IllegalStateException.class, () -> store.readRecord(0));
            assertThrows(IllegalStateException.class, () -> store.deltasSegment());
        }
    }
}
