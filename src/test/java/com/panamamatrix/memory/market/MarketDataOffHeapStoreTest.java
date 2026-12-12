package com.panamamatrix.memory.market;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.panamamatrix.memory.OffHeapMemoryManager;
import com.panamamatrix.memory.OffHeapMemoryManager.AllocationScope;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;

class MarketDataOffHeapStoreTest {

    @Test
    void shouldRegisterMetadataInHeapAndStoreMultipleStockRecordsOffHeap() {
        try (MarketDataOffHeapStore store = MarketDataOffHeapStore.create(16)) {
            int s0 = store.registerStock(new StockMetadata(101, "reliance", "Reliance Industries Ltd"));
            int s1 = store.registerStock(new StockMetadata(102, "TCS", "Tata Consultancy Services"));

            assertEquals(0, s0);
            assertEquals(1, s1);
            assertEquals(2, store.getRegisteredCount());
            assertEquals("RELIANCE", store.getMetadata(0).orElseThrow().symbol());
            assertEquals(1, store.findIndexBySymbol("tcs"));
            assertEquals(0, store.findIndexByStockId(101));

            MarketDataRecord rec0 = MarketDataRecord.of(101, 2950.50, 2900.00, 1_250_000L, 1_765_460_000_000L);
            MarketDataRecord rec1 = new MarketDataRecord(102, 4120.00, 4150.00, 820_000L, -0.7228915, 1_765_460_000_000L);
            store.writeRecord(s0, rec0);
            store.writeRecord(s1, rec1);

            assertEquals(rec0, store.readBySymbol("RELIANCE"));
            assertEquals(rec1, store.readRecord(s1));
            assertEquals(2950.50, store.readLastTradedPrice(s0));
            assertEquals(2900.00, store.readPreviousClose(s0));
            assertEquals(1_250_000L, store.readVolume(s0));
            assertEquals(1_765_460_000_000L, store.readTimestamp(s0));
            assertEquals(101, store.readStockId(s0));
        }
    }

    @Test
    void shouldSupportLargeDatasetAcrossThousandsOfNseStocks() {
        final int nseStockCount = 3_000;
        try (MarketDataOffHeapStore store = MarketDataOffHeapStore.create(nseStockCount)) {
            List<StockMetadata> metadataList = new ArrayList<>(nseStockCount);
            List<MarketDataRecord> records = new ArrayList<>(nseStockCount);

            for (int i = 0; i < nseStockCount; i++) {
                int id = 10_000 + i;
                metadataList.add(new StockMetadata(id, "NSE" + id, "NSE Listed Company " + id));
                double prevClose = 100.0 + (i % 500) * 2.5;
                double ltp = prevClose + ((i % 7) - 3) * 1.25;
                records.add(MarketDataRecord.of(id, ltp, prevClose, 10_000L + i * 10L, 1_765_460_000_000L + i));
            }

            int[] assignedSlots = store.registerStocks(metadataList);
            assertEquals(nseStockCount, assignedSlots.length);
            store.writeBatch(0, records);

            List<MarketDataRecord> readBack = store.readBatch(0, nseStockCount);
            assertEquals(records, readBack);

            double[] prices = new double[500];
            store.readLastTradedPricesBatch(2_500, prices, 0, 500);
            for (int i = 0; i < 500; i++) {
                assertEquals(records.get(2_500 + i).lastTradedPrice(), prices[i]);
            }
        }
    }

    @Test
    void shouldSupportRepeatedInPlaceUpdatesAndBatchUpdates() {
        try (MarketDataOffHeapStore store = MarketDataOffHeapStore.create(4)) {
            int[] ids = {1, 2, 3, 4};
            double[] ltps = {100.0, 200.0, 300.0, 400.0};
            double[] prevs = {100.0, 200.0, 300.0, 400.0};
            long[] vols = {10L, 20L, 30L, 40L};
            double[] pcts = {0.0, 0.0, 0.0, 0.0};
            long[] times = {1000L, 1000L, 1000L, 1000L};

            store.writeBatch(0, ids, ltps, prevs, vols, pcts, times);

            for (int tick = 1; tick <= 50; tick++) {
                double newPrice = 100.0 + tick;
                store.updateLastTradedPrice(0, newPrice, 1000L + tick);
            }
            assertEquals(150.0, store.readLastTradedPrice(0));
            assertEquals(50.0, store.readPercentageChange(0), 1e-9);
            assertEquals(1050L, store.readTimestamp(0));

            store.updateQuote(1, 220.0, 999L, 10.0, 2000L);
            assertEquals(220.0, store.readLastTradedPrice(1));
            assertEquals(999L, store.readVolume(1));

            store.updateLastTradedPricesBatch(
                    2, new double[] {330.0, 360.0}, new long[] {3000L, 3001L});
            assertEquals(330.0, store.readLastTradedPrice(2));
            assertEquals(10.0, store.readPercentageChange(2), 1e-9);
            assertEquals(360.0, store.readLastTradedPrice(3));
            assertEquals(-10.0, store.readPercentageChange(3), 1e-9);
        }
    }

    @Test
    void shouldEnforceCapacityLimitsInvalidIndexesAndInputValidation() {
        assertThrows(IllegalArgumentException.class, () -> MarketDataOffHeapStore.create(0));
        assertThrows(IllegalArgumentException.class, () -> MarketDataOffHeapStore.create(-5));
        assertThrows(NullPointerException.class, () -> new MarketDataOffHeapStore(null, 10));

        try (MarketDataOffHeapStore store = MarketDataOffHeapStore.create(2)) {
            store.registerStock(new StockMetadata(1, "INFY", "Infosys"));
            store.registerStock(new StockMetadata(2, "WIPRO", "Wipro"));

            // Capacity limit for metadata registration
            assertThrows(IllegalStateException.class,
                    () -> store.registerStock(new StockMetadata(3, "HCLTECH", "HCL")));

            // Duplicate ID / symbol checks before capacity check or via registerStocks
            assertThrows(IllegalArgumentException.class,
                    () -> MarketDataRecord.of(-1, 100.0, 100.0, 10L, 1L));
            assertThrows(IllegalArgumentException.class,
                    () -> MarketDataRecord.of(1, Double.NaN, 100.0, 10L, 1L));
            assertThrows(IllegalArgumentException.class,
                    () -> MarketDataRecord.of(1, -1.0, 100.0, 10L, 1L));
            assertThrows(IllegalArgumentException.class,
                    () -> MarketDataRecord.of(1, 100.0, 100.0, -5L, 1L));
            assertThrows(IllegalArgumentException.class,
                    () -> new StockMetadata(10, "   ", "Blank Symbol"));

            // Mismatched stockId on registered slot
            assertThrows(IllegalArgumentException.class,
                    () -> store.writeRecord(0, MarketDataRecord.of(999, 100.0, 100.0, 10L, 1L)));

            // Invalid indexes & batch capacity overflow
            assertThrows(IndexOutOfBoundsException.class, () -> store.readRecord(-1));
            assertThrows(IndexOutOfBoundsException.class, () -> store.readRecord(2));
            assertThrows(IndexOutOfBoundsException.class,
                    () -> store.writeBatch(1, List.of(
                            MarketDataRecord.of(2, 10.0, 10.0, 1L, 1L),
                            MarketDataRecord.of(3, 10.0, 10.0, 1L, 1L))));

            // Failed batch with mismatched stockId must leave slot 0 unmodified
            store.writeRecord(0, MarketDataRecord.of(1, 1500.0, 1480.0, 50L, 10L));
            assertThrows(IllegalArgumentException.class,
                    () -> store.writeBatch(0, List.of(
                            MarketDataRecord.of(1, 1600.0, 1480.0, 60L, 20L),
                            MarketDataRecord.of(999, 500.0, 500.0, 10L, 20L))));
            assertEquals(1500.0, store.readLastTradedPrice(0));
        }
    }

    @Test
    void shouldCleanUpRepeatedAllocationsAndRejectAccessAfterClosing() {
        for (int cycle = 0; cycle < 10; cycle++) {
            try (MarketDataOffHeapStore store = MarketDataOffHeapStore.create(500)) {
                store.writeRecord(0, MarketDataRecord.of(1, 100.0 + cycle, 100.0, 10L, 1L));
                assertEquals(100.0 + cycle, store.readLastTradedPrice(0));
            }
        }

        MarketDataOffHeapStore standalone = MarketDataOffHeapStore.create(4);
        standalone.close();
        assertTrue(standalone.isClosed());
        assertTrue(standalone.getMemoryManager().isClosed());
        assertDoesNotThrow(standalone::close);
        assertThrows(IllegalStateException.class, () -> standalone.readRecord(0));
        assertThrows(IllegalStateException.class, () -> standalone.lastTradedPricesSegment());

        // Borrowed manager remains open when store closes, until manager itself closes
        try (OffHeapMemoryManager sharedManager = OffHeapMemoryManager.confined()) {
            MarketDataOffHeapStore borrowed = new MarketDataOffHeapStore(sharedManager, 4);
            borrowed.writeRecord(0, MarketDataRecord.of(7, 250.0, 245.0, 100L, 5L));
            borrowed.close();
            assertTrue(borrowed.isClosed());
            assertFalse(sharedManager.isClosed());
            assertThrows(IllegalStateException.class, () -> borrowed.readRecord(0));
        }
    }

    @Test
    void shouldSupportConcurrentWritesOnDisjointSlotsWhenShared() throws Exception {
        int workers = 4;
        int slotsPerWorker = 250;
        int capacity = workers * slotsPerWorker;

        try (MarketDataOffHeapStore store = MarketDataOffHeapStore.create(AllocationScope.SHARED, capacity);
                ExecutorService pool = Executors.newFixedThreadPool(workers)) {
            CountDownLatch gate = new CountDownLatch(1);
            List<Future<?>> futures = new ArrayList<>(workers);
            for (int w = 0; w < workers; w++) {
                final int worker = w;
                futures.add(pool.submit(() -> {
                    gate.await();
                    int start = worker * slotsPerWorker;
                    for (int i = 0; i < slotsPerWorker; i++) {
                        int idx = start + i;
                        store.writeRecord(idx, MarketDataRecord.of(idx, 100.0 + idx, 100.0, 1000L + idx, 5000L));
                    }
                    return null;
                }));
            }
            gate.countDown();
            for (Future<?> f : futures) {
                f.get();
            }
            for (int i = 0; i < capacity; i++) {
                assertEquals(100.0 + i, store.readLastTradedPrice(i));
            }
        }
    }
}
