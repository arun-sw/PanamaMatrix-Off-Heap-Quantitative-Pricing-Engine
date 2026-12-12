package com.panamamatrix.memory.market;

import com.panamamatrix.memory.OffHeapMemoryManager;
import com.panamamatrix.memory.OffHeapMemoryManager.AllocationScope;
import java.lang.foreign.MemorySegment;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Reusable off-heap columnar (Struct-of-Arrays) storage for NSE equity market data backed by
 * {@link OffHeapMemoryManager}.
 *
 * <p>All numerical market fields ({@code stockId}, {@code lastTradedPrice}, {@code previousClose},
 * {@code volume}, {@code percentageChange}, {@code timestampEpochMillis}) reside in 64-byte
 * cache-line aligned native {@link MemorySegment} columns so downstream Vector API SIMD kernels
 * and pricing engines can operate directly on contiguous native memory. Stock symbols and company
 * names remain in Java heap memory with bidirectional lookups between stock identifiers, symbols,
 * and slot indices.
 *
 * <h2>Thread-Safety</h2>
 * <ul>
 *   <li>Metadata registration ({@link #registerStock(StockMetadata)}) is synchronized on this
 *       instance to guarantee unique slot assignment and consistent symbol/id maps.</li>
 *   <li>When backed by {@link AllocationScope#CONFINED}, all numerical reads/writes must occur
 *       on the owning thread.</li>
 *   <li>When backed by {@link AllocationScope#SHARED}, concurrent numerical reads/writes across
 *       threads are safe only on disjoint slot indices.</li>
 * </ul>
 */
public final class MarketDataOffHeapStore implements AutoCloseable {

    private final OffHeapMemoryManager memoryManager;
    private final boolean ownsMemoryManager;
    private final int capacity;
    private final AtomicBoolean closed = new AtomicBoolean(false);

    // Off-heap columnar numerical buffers (64-byte aligned)
    private final MemorySegment stockIdsSegment;
    private final MemorySegment lastTradedPricesSegment;
    private final MemorySegment previousClosesSegment;
    private final MemorySegment volumesSegment;
    private final MemorySegment percentageChangesSegment;
    private final MemorySegment timestampsSegment;

    // Heap-resident metadata mappings
    private final StockMetadata[] metadataBySlot;
    private final Map<Integer, Integer> stockIdToSlot = new ConcurrentHashMap<>();
    private final Map<String, Integer> symbolToSlot = new ConcurrentHashMap<>();
    private final Object registrationLock = new Object();
    private volatile int registeredCount = 0;

    /**
     * Creates a market data store borrowing an existing {@link OffHeapMemoryManager}.
     * Closing this store detaches the store without closing the borrowed {@code memoryManager}.
     *
     * @param memoryManager active off-heap memory manager
     * @param capacity      maximum number of stock records; must be positive
     */
    public MarketDataOffHeapStore(OffHeapMemoryManager memoryManager, int capacity) {
        this(memoryManager, capacity, false);
    }

    private MarketDataOffHeapStore(
            OffHeapMemoryManager memoryManager, int capacity, boolean ownsMemoryManager) {
        this.memoryManager = Objects.requireNonNull(memoryManager, "OffHeapMemoryManager must not be null");
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be positive, got: " + capacity);
        }
        this.capacity = capacity;
        this.ownsMemoryManager = ownsMemoryManager;
        this.metadataBySlot = new StockMetadata[capacity];

        try {
            long align = OffHeapMemoryManager.CACHE_LINE_ALIGNMENT;
            this.stockIdsSegment = memoryManager.allocateInts(capacity, align);
            this.lastTradedPricesSegment = memoryManager.allocateDoubles(capacity, align);
            this.previousClosesSegment = memoryManager.allocateDoubles(capacity, align);
            this.volumesSegment = memoryManager.allocateLongs(capacity, align);
            this.percentageChangesSegment = memoryManager.allocateDoubles(capacity, align);
            this.timestampsSegment = memoryManager.allocateLongs(capacity, align);
        } catch (RuntimeException e) {
            if (ownsMemoryManager) {
                memoryManager.close();
            }
            this.closed.set(true);
            throw e;
        }
    }

    /**
     * Creates a confined {@code MarketDataOffHeapStore} owning its own {@link OffHeapMemoryManager}.
     */
    public static MarketDataOffHeapStore create(int capacity) {
        return create(AllocationScope.CONFINED, capacity);
    }

    /**
     * Creates a {@code MarketDataOffHeapStore} with the given {@link AllocationScope} and owning
     * its own {@link OffHeapMemoryManager}.
     */
    public static MarketDataOffHeapStore create(AllocationScope scope, int capacity) {
        Objects.requireNonNull(scope, "AllocationScope must not be null");
        if (capacity <= 0) {
            throw new IllegalArgumentException("Capacity must be positive, got: " + capacity);
        }
        OffHeapMemoryManager manager = new OffHeapMemoryManager(scope);
        try {
            return new MarketDataOffHeapStore(manager, capacity, true);
        } catch (RuntimeException e) {
            manager.close();
            throw e;
        }
    }

    // -------------------------------------------------------------------------
    // Heap metadata registration and lookup
    // -------------------------------------------------------------------------

    /**
     * Registers stock metadata in heap memory, assigns the next free off-heap slot index, and
     * writes its {@code stockId} into the native {@code stockIds} segment.
     *
     * @param metadata stock metadata to register
     * @return assigned slot index in {@code [0, capacity)}
     * @throws IllegalStateException    if store is closed or capacity is exhausted
     * @throws IllegalArgumentException if {@code stockId} or {@code symbol} is already registered
     */
    public int registerStock(StockMetadata metadata) {
        Objects.requireNonNull(metadata, "StockMetadata must not be null");
        ensureOpen();
        synchronized (registrationLock) {
            ensureOpen();
            if (registeredCount >= capacity) {
                throw new IllegalStateException(
                        "MarketDataOffHeapStore capacity reached (" + capacity + " stocks)");
            }
            if (stockIdToSlot.containsKey(metadata.stockId())) {
                throw new IllegalArgumentException(
                        "Duplicate stock identifier: " + metadata.stockId());
            }
            if (symbolToSlot.containsKey(metadata.symbol())) {
                throw new IllegalArgumentException(
                        "Duplicate stock symbol: " + metadata.symbol());
            }

            int slot = registeredCount;
            memoryManager.writeIntAtIndex(stockIdsSegment, slot, metadata.stockId());
            metadataBySlot[slot] = metadata;
            stockIdToSlot.put(metadata.stockId(), slot);
            symbolToSlot.put(metadata.symbol(), slot);
            registeredCount = slot + 1;
            return slot;
        }
    }

    /**
     * Registers a batch of stock metadata entries in order, validating capacity and uniqueness
     * before mutating state.
     *
     * @return array of assigned slot indices corresponding to {@code metadataList}
     */
    public int[] registerStocks(List<StockMetadata> metadataList) {
        Objects.requireNonNull(metadataList, "Metadata list must not be null");
        ensureOpen();
        synchronized (registrationLock) {
            ensureOpen();
            if (metadataList.size() > capacity - registeredCount) {
                throw new IllegalStateException(
                        "Cannot register " + metadataList.size()
                                + " stocks; remaining capacity is " + (capacity - registeredCount));
            }
            int[] slots = new int[metadataList.size()];
            for (int i = 0; i < metadataList.size(); i++) {
                StockMetadata md = Objects.requireNonNull(metadataList.get(i), "Metadata element must not be null");
                if (stockIdToSlot.containsKey(md.stockId())) {
                    throw new IllegalArgumentException("Duplicate stock identifier: " + md.stockId());
                }
                if (symbolToSlot.containsKey(md.symbol())) {
                    throw new IllegalArgumentException("Duplicate stock symbol: " + md.symbol());
                }
                // Check duplicates within the incoming batch as well
                for (int j = 0; j < i; j++) {
                    StockMetadata prev = metadataList.get(j);
                    if (prev.stockId() == md.stockId()) {
                        throw new IllegalArgumentException("Duplicate stock identifier in batch: " + md.stockId());
                    }
                    if (prev.symbol().equals(md.symbol())) {
                        throw new IllegalArgumentException("Duplicate stock symbol in batch: " + md.symbol());
                    }
                }
            }
            for (int i = 0; i < metadataList.size(); i++) {
                slots[i] = registerStock(metadataList.get(i));
            }
            return slots;
        }
    }

    public Optional<StockMetadata> getMetadata(int index) {
        ensureOpen();
        validateIndex(index);
        return Optional.ofNullable(metadataBySlot[index]);
    }

    public Optional<StockMetadata> getMetadataByStockId(int stockId) {
        ensureOpen();
        Integer slot = stockIdToSlot.get(stockId);
        return slot == null ? Optional.empty() : Optional.ofNullable(metadataBySlot[slot]);
    }

    public Optional<StockMetadata> getMetadataBySymbol(String symbol) {
        ensureOpen();
        if (symbol == null) {
            return Optional.empty();
        }
        Integer slot = symbolToSlot.get(normalizeSymbol(symbol));
        return slot == null ? Optional.empty() : Optional.ofNullable(metadataBySlot[slot]);
    }

    public int findIndexByStockId(int stockId) {
        ensureOpen();
        Integer slot = stockIdToSlot.get(stockId);
        return slot == null ? -1 : slot;
    }

    public int findIndexBySymbol(String symbol) {
        ensureOpen();
        if (symbol == null) {
            return -1;
        }
        Integer slot = symbolToSlot.get(normalizeSymbol(symbol));
        return slot == null ? -1 : slot;
    }

    // -------------------------------------------------------------------------
    // Indexed single-record operations
    // -------------------------------------------------------------------------

    /**
     * Writes all numerical fields of {@code record} to slot {@code index}.
     * If metadata is already registered at {@code index}, verifies that {@code record.stockId()}
     * matches the registered metadata's {@code stockId}.
     */
    public void writeRecord(int index, MarketDataRecord record) {
        Objects.requireNonNull(record, "MarketDataRecord must not be null");
        ensureOpen();
        validateIndex(index);
        validateRegisteredStockIdMatch(index, record.stockId());

        memoryManager.writeIntAtIndex(stockIdsSegment, index, record.stockId());
        memoryManager.writeDoubleAtIndex(lastTradedPricesSegment, index, record.lastTradedPrice());
        memoryManager.writeDoubleAtIndex(previousClosesSegment, index, record.previousClose());
        memoryManager.writeLongAtIndex(volumesSegment, index, record.volume());
        memoryManager.writeDoubleAtIndex(percentageChangesSegment, index, record.percentageChange());
        memoryManager.writeLongAtIndex(timestampsSegment, index, record.timestampEpochMillis());
    }

    /**
     * Reads all numerical fields at slot {@code index} into a {@link MarketDataRecord}.
     */
    public MarketDataRecord readRecord(int index) {
        ensureOpen();
        validateIndex(index);
        return new MarketDataRecord(
                memoryManager.readIntAtIndex(stockIdsSegment, index),
                memoryManager.readDoubleAtIndex(lastTradedPricesSegment, index),
                memoryManager.readDoubleAtIndex(previousClosesSegment, index),
                memoryManager.readLongAtIndex(volumesSegment, index),
                memoryManager.readDoubleAtIndex(percentageChangesSegment, index),
                memoryManager.readLongAtIndex(timestampsSegment, index));
    }

    /**
     * Looks up a registered stock by {@code symbol} and reads its off-heap record.
     */
    public MarketDataRecord readBySymbol(String symbol) {
        Objects.requireNonNull(symbol, "Stock symbol must not be null");
        int index = findIndexBySymbol(symbol);
        if (index < 0) {
            throw new IllegalArgumentException("Unknown stock symbol: " + symbol);
        }
        return readRecord(index);
    }

    /**
     * Updates quote fields in-place at slot {@code index} without touching {@code stockId} or
     * {@code previousClose}.
     */
    public void updateQuote(
            int index,
            double lastTradedPrice,
            long volume,
            double percentageChange,
            long timestampEpochMillis) {
        ensureOpen();
        validateIndex(index);
        MarketDataRecord.validateNonNegativeFinite(lastTradedPrice, "Last traded price");
        if (volume < 0L) {
            throw new IllegalArgumentException("Trading volume must be non-negative, got: " + volume);
        }
        if (!Double.isFinite(percentageChange)) {
            throw new IllegalArgumentException("Percentage change must be finite, got: " + percentageChange);
        }
        if (timestampEpochMillis < 0L) {
            throw new IllegalArgumentException("Timestamp must be non-negative, got: " + timestampEpochMillis);
        }

        memoryManager.writeDoubleAtIndex(lastTradedPricesSegment, index, lastTradedPrice);
        memoryManager.writeLongAtIndex(volumesSegment, index, volume);
        memoryManager.writeDoubleAtIndex(percentageChangesSegment, index, percentageChange);
        memoryManager.writeLongAtIndex(timestampsSegment, index, timestampEpochMillis);
    }

    /**
     * Updates {@code lastTradedPrice} and {@code timestampEpochMillis} at slot {@code index},
     * automatically recalculating {@code percentageChange} from the stored {@code previousClose}.
     */
    public void updateLastTradedPrice(int index, double lastTradedPrice, long timestampEpochMillis) {
        ensureOpen();
        validateIndex(index);
        MarketDataRecord.validateNonNegativeFinite(lastTradedPrice, "Last traded price");
        if (timestampEpochMillis < 0L) {
            throw new IllegalArgumentException("Timestamp must be non-negative, got: " + timestampEpochMillis);
        }
        double previousClose = memoryManager.readDoubleAtIndex(previousClosesSegment, index);
        double pctChange = MarketDataRecord.computePercentageChange(lastTradedPrice, previousClose);

        memoryManager.writeDoubleAtIndex(lastTradedPricesSegment, index, lastTradedPrice);
        memoryManager.writeDoubleAtIndex(percentageChangesSegment, index, pctChange);
        memoryManager.writeLongAtIndex(timestampsSegment, index, timestampEpochMillis);
    }

    public int readStockId(int index) {
        ensureOpen();
        validateIndex(index);
        return memoryManager.readIntAtIndex(stockIdsSegment, index);
    }

    public double readLastTradedPrice(int index) {
        ensureOpen();
        validateIndex(index);
        return memoryManager.readDoubleAtIndex(lastTradedPricesSegment, index);
    }

    public double readPreviousClose(int index) {
        ensureOpen();
        validateIndex(index);
        return memoryManager.readDoubleAtIndex(previousClosesSegment, index);
    }

    public long readVolume(int index) {
        ensureOpen();
        validateIndex(index);
        return memoryManager.readLongAtIndex(volumesSegment, index);
    }

    public double readPercentageChange(int index) {
        ensureOpen();
        validateIndex(index);
        return memoryManager.readDoubleAtIndex(percentageChangesSegment, index);
    }

    public long readTimestamp(int index) {
        ensureOpen();
        validateIndex(index);
        return memoryManager.readLongAtIndex(timestampsSegment, index);
    }

    // -------------------------------------------------------------------------
    // Batch operations (validated before mutating native memory)
    // -------------------------------------------------------------------------

    /**
     * Writes a contiguous batch of {@link MarketDataRecord} instances starting at {@code startIndex}.
     * All indices and records are validated before any native memory is updated.
     */
    public void writeBatch(int startIndex, List<MarketDataRecord> records) {
        Objects.requireNonNull(records, "Records list must not be null");
        ensureOpen();
        int count = records.size();
        validateBatchRange(startIndex, count);
        if (count == 0) {
            return;
        }

        int[] ids = new int[count];
        double[] ltps = new double[count];
        double[] prevCloses = new double[count];
        long[] vols = new long[count];
        double[] pcts = new double[count];
        long[] times = new long[count];

        for (int i = 0; i < count; i++) {
            MarketDataRecord rec = Objects.requireNonNull(records.get(i), "Record element must not be null");
            validateRegisteredStockIdMatch(startIndex + i, rec.stockId());
            ids[i] = rec.stockId();
            ltps[i] = rec.lastTradedPrice();
            prevCloses[i] = rec.previousClose();
            vols[i] = rec.volume();
            pcts[i] = rec.percentageChange();
            times[i] = rec.timestampEpochMillis();
        }

        writeBatchArraysUnchecked(startIndex, ids, ltps, prevCloses, vols, pcts, times, count);
    }

    /**
     * Writes primitive arrays directly into off-heap columns starting at {@code startIndex} without
     * per-record heap object allocation.
     */
    public void writeBatch(
            int startIndex,
            int[] stockIds,
            double[] lastTradedPrices,
            double[] previousCloses,
            long[] volumes,
            double[] percentageChanges,
            long[] timestamps) {
        Objects.requireNonNull(stockIds, "stockIds must not be null");
        Objects.requireNonNull(lastTradedPrices, "lastTradedPrices must not be null");
        Objects.requireNonNull(previousCloses, "previousCloses must not be null");
        Objects.requireNonNull(volumes, "volumes must not be null");
        Objects.requireNonNull(percentageChanges, "percentageChanges must not be null");
        Objects.requireNonNull(timestamps, "timestamps must not be null");
        ensureOpen();

        int count = stockIds.length;
        if (lastTradedPrices.length != count
                || previousCloses.length != count
                || volumes.length != count
                || percentageChanges.length != count
                || timestamps.length != count) {
            throw new IllegalArgumentException("All batch arrays must have identical length");
        }
        validateBatchRange(startIndex, count);
        if (count == 0) {
            return;
        }

        for (int i = 0; i < count; i++) {
            MarketDataRecord.validateFields(
                    stockIds[i],
                    lastTradedPrices[i],
                    previousCloses[i],
                    volumes[i],
                    percentageChanges[i],
                    timestamps[i]);
            validateRegisteredStockIdMatch(startIndex + i, stockIds[i]);
        }

        writeBatchArraysUnchecked(
                startIndex, stockIds, lastTradedPrices, previousCloses, volumes, percentageChanges, timestamps, count);
    }

    /**
     * Reads {@code count} consecutive records starting at {@code startIndex}.
     */
    public List<MarketDataRecord> readBatch(int startIndex, int count) {
        ensureOpen();
        validateBatchRange(startIndex, count);
        if (count == 0) {
            return List.of();
        }

        int[] ids = new int[count];
        double[] ltps = new double[count];
        double[] prevCloses = new double[count];
        long[] vols = new long[count];
        double[] pcts = new double[count];
        long[] times = new long[count];

        long intOffset = (long) startIndex * Integer.BYTES;
        long doubleOffset = (long) startIndex * Double.BYTES;
        long longOffset = (long) startIndex * Long.BYTES;

        memoryManager.readInts(stockIdsSegment, intOffset, ids, 0, count);
        memoryManager.readDoubles(lastTradedPricesSegment, doubleOffset, ltps, 0, count);
        memoryManager.readDoubles(previousClosesSegment, doubleOffset, prevCloses, 0, count);
        memoryManager.readLongs(volumesSegment, longOffset, vols, 0, count);
        memoryManager.readDoubles(percentageChangesSegment, doubleOffset, pcts, 0, count);
        memoryManager.readLongs(timestampsSegment, longOffset, times, 0, count);

        List<MarketDataRecord> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            result.add(new MarketDataRecord(ids[i], ltps[i], prevCloses[i], vols[i], pcts[i], times[i]));
        }
        return result;
    }

    /**
     * Bulk-reads {@code count} last traded prices starting at {@code startIndex} into
     * {@code destination[destinationIndex..]} without creating record objects.
     */
    public void readLastTradedPricesBatch(
            int startIndex, double[] destination, int destinationIndex, int count) {
        Objects.requireNonNull(destination, "Destination array must not be null");
        ensureOpen();
        validateBatchRange(startIndex, count);
        memoryManager.readDoubles(
                lastTradedPricesSegment,
                (long) startIndex * Double.BYTES,
                destination,
                destinationIndex,
                count);
    }

    /**
     * Updates {@code lastTradedPrices}, {@code timestamps}, and recomputed {@code percentageChanges}
     * in batch starting at {@code startIndex}.
     */
    public void updateLastTradedPricesBatch(
            int startIndex, double[] newPrices, long[] newTimestamps) {
        Objects.requireNonNull(newPrices, "newPrices must not be null");
        Objects.requireNonNull(newTimestamps, "newTimestamps must not be null");
        if (newPrices.length != newTimestamps.length) {
            throw new IllegalArgumentException("newPrices and newTimestamps must have equal length");
        }
        ensureOpen();
        int count = newPrices.length;
        validateBatchRange(startIndex, count);
        if (count == 0) {
            return;
        }

        double[] prevCloses = new double[count];
        long doubleOffset = (long) startIndex * Double.BYTES;
        memoryManager.readDoubles(previousClosesSegment, doubleOffset, prevCloses, 0, count);

        double[] pctChanges = new double[count];
        for (int i = 0; i < count; i++) {
            MarketDataRecord.validateNonNegativeFinite(newPrices[i], "Last traded price");
            if (newTimestamps[i] < 0L) {
                throw new IllegalArgumentException(
                        "Timestamp must be non-negative, got: " + newTimestamps[i]);
            }
            pctChanges[i] = MarketDataRecord.computePercentageChange(newPrices[i], prevCloses[i]);
        }

        memoryManager.writeDoubles(lastTradedPricesSegment, doubleOffset, newPrices, 0, count);
        memoryManager.writeDoubles(percentageChangesSegment, doubleOffset, pctChanges, 0, count);
        memoryManager.writeLongs(timestampsSegment, (long) startIndex * Long.BYTES, newTimestamps, 0, count);
    }

    // -------------------------------------------------------------------------
    // Zero-copy native column segment accessors (Vector API / Pricing modules)
    // -------------------------------------------------------------------------

    public MemorySegment stockIdsSegment() {
        ensureOpen();
        return stockIdsSegment;
    }

    public MemorySegment lastTradedPricesSegment() {
        ensureOpen();
        return lastTradedPricesSegment;
    }

    public MemorySegment previousClosesSegment() {
        ensureOpen();
        return previousClosesSegment;
    }

    public MemorySegment volumesSegment() {
        ensureOpen();
        return volumesSegment;
    }

    public MemorySegment percentageChangesSegment() {
        ensureOpen();
        return percentageChangesSegment;
    }

    public MemorySegment timestampsSegment() {
        ensureOpen();
        return timestampsSegment;
    }

    public OffHeapMemoryManager getMemoryManager() {
        return memoryManager;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getRegisteredCount() {
        return registeredCount;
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

    private void writeBatchArraysUnchecked(
            int startIndex,
            int[] stockIds,
            double[] lastTradedPrices,
            double[] previousCloses,
            long[] volumes,
            double[] percentageChanges,
            long[] timestamps,
            int count) {
        long intOffset = (long) startIndex * Integer.BYTES;
        long doubleOffset = (long) startIndex * Double.BYTES;
        long longOffset = (long) startIndex * Long.BYTES;

        memoryManager.writeInts(stockIdsSegment, intOffset, stockIds, 0, count);
        memoryManager.writeDoubles(lastTradedPricesSegment, doubleOffset, lastTradedPrices, 0, count);
        memoryManager.writeDoubles(previousClosesSegment, doubleOffset, previousCloses, 0, count);
        memoryManager.writeLongs(volumesSegment, longOffset, volumes, 0, count);
        memoryManager.writeDoubles(percentageChangesSegment, doubleOffset, percentageChanges, 0, count);
        memoryManager.writeLongs(timestampsSegment, longOffset, timestamps, 0, count);
    }

    private void ensureOpen() {
        if (isClosed()) {
            throw new IllegalStateException("MarketDataOffHeapStore is closed.");
        }
    }

    private void validateIndex(int index) {
        if (index < 0 || index >= capacity) {
            throw new IndexOutOfBoundsException(
                    "Stock slot index " + index + " out of bounds for capacity " + capacity);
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

    private void validateRegisteredStockIdMatch(int index, int stockId) {
        StockMetadata registered = metadataBySlot[index];
        if (registered != null && registered.stockId() != stockId) {
            throw new IllegalArgumentException(
                    "Slot " + index + " is registered to stockId " + registered.stockId()
                            + ", cannot write mismatched stockId " + stockId);
        }
    }

    private static String normalizeSymbol(String symbol) {
        return symbol.trim().toUpperCase(Locale.ROOT);
    }
}
