package com.panamamatrix.memory.benchmark;

import com.panamamatrix.memory.OffHeapMemoryManager;
import com.panamamatrix.memory.market.MarketDataOffHeapStore;
import com.panamamatrix.memory.market.MarketDataRecord;
import java.lang.foreign.MemorySegment;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;
import org.openjdk.jmh.infra.Blackhole;
import org.openjdk.jmh.runner.Runner;
import org.openjdk.jmh.runner.RunnerException;
import org.openjdk.jmh.runner.options.Options;
import org.openjdk.jmh.runner.options.OptionsBuilder;
import org.openjdk.jmh.runner.options.TimeValue;

/**
 * JMH microbenchmarks comparing JVM heap vs. Project Panama off-heap storage, single-record vs.
 * batch operations, dataset size scaling, and allocation/cleanup overhead.
 *
 * <p>Run after {@code mvn test-compile} using the JMH {@link #main(String[])} entry point.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 2, time = 500, timeUnit = TimeUnit.MILLISECONDS)
@Measurement(iterations = 3, time = 500, timeUnit = TimeUnit.MILLISECONDS)
@Fork(1)
@State(Scope.Thread)
public class OffHeapStorageJmhBenchmark {

    @Param({"1000", "10000", "50000"})
    public int datasetSize;

    private MarketDataOffHeapStore offHeapStore;
    private MarketDataRecord[] heapRecords;
    private int[] stockIds;
    private double[] prices;
    private double[] previousCloses;
    private long[] volumes;
    private double[] percentageChanges;
    private long[] timestamps;
    private double[] priceReadBuffer;
    private double[] heapColumnPrices;

    @Setup(Level.Trial)
    public void setUp() {
        offHeapStore = MarketDataOffHeapStore.create(datasetSize);
        heapRecords = new MarketDataRecord[datasetSize];
        stockIds = new int[datasetSize];
        prices = new double[datasetSize];
        previousCloses = new double[datasetSize];
        volumes = new long[datasetSize];
        percentageChanges = new double[datasetSize];
        timestamps = new long[datasetSize];
        priceReadBuffer = new double[datasetSize];
        heapColumnPrices = new double[datasetSize];

        long ts = 1_765_460_000_000L;
        for (int i = 0; i < datasetSize; i++) {
            stockIds[i] = 1_000 + i;
            previousCloses[i] = 500.0 + (i % 500);
            prices[i] = previousCloses[i] + 5.25;
            volumes[i] = 100_000L + i;
            percentageChanges[i] = ((prices[i] - previousCloses[i]) / previousCloses[i]) * 100.0;
            timestamps[i] = ts + i;
            heapRecords[i] = new MarketDataRecord(
                    stockIds[i], prices[i], previousCloses[i], volumes[i], percentageChanges[i], timestamps[i]);
            heapColumnPrices[i] = prices[i];
        }

        offHeapStore.writeBatch(
                0, stockIds, prices, previousCloses, volumes, percentageChanges, timestamps);
    }

    @TearDown(Level.Trial)
    public void tearDown() {
        if (offHeapStore != null) {
            offHeapStore.close();
        }
    }

    // -------------------------------------------------------------------------
    // 1. Single-record vs. batch price reads (Heap vs. Off-Heap)
    // -------------------------------------------------------------------------

    @Benchmark
    public double heapRecordArraySingleReadSum() {
        double sum = 0.0;
        for (int i = 0; i < datasetSize; i++) {
            sum += heapRecords[i].lastTradedPrice();
        }
        return sum;
    }

    @Benchmark
    public double offHeapSinglePriceReadLoop() {
        double sum = 0.0;
        for (int i = 0; i < datasetSize; i++) {
            sum += offHeapStore.readLastTradedPrice(i);
        }
        return sum;
    }

    @Benchmark
    public double offHeapDirectSegmentPriceReadLoop() {
        OffHeapMemoryManager mm = offHeapStore.getMemoryManager();
        MemorySegment seg = offHeapStore.lastTradedPricesSegment();
        double sum = 0.0;
        for (int i = 0; i < datasetSize; i++) {
            sum += mm.readDoubleAtIndex(seg, i);
        }
        return sum;
    }

    @Benchmark
    public double offHeapBatchPriceRead() {
        offHeapStore.readLastTradedPricesBatch(0, priceReadBuffer, 0, datasetSize);
        double sum = 0.0;
        for (int i = 0; i < datasetSize; i++) {
            sum += priceReadBuffer[i];
        }
        return sum;
    }

    // -------------------------------------------------------------------------
    // 2. Single-record vs. batch writes/updates (Heap vs. Off-Heap)
    // -------------------------------------------------------------------------

    @Benchmark
    public void heapRecordArrayWriteLoop(Blackhole bh) {
        for (int i = 0; i < datasetSize; i++) {
            heapRecords[i] = new MarketDataRecord(
                    stockIds[i], prices[i], previousCloses[i], volumes[i], percentageChanges[i], timestamps[i]);
        }
        bh.consume(heapRecords);
    }

    @Benchmark
    public void heapPrimitiveArrayBatchCopy(Blackhole bh) {
        System.arraycopy(prices, 0, heapColumnPrices, 0, datasetSize);
        bh.consume(heapColumnPrices);
    }

    @Benchmark
    public void offHeapSingleRecordWriteLoop() {
        for (int i = 0; i < datasetSize; i++) {
            offHeapStore.writeRecord(i, heapRecords[i]);
        }
    }

    @Benchmark
    public void offHeapBatchPrimitiveWrite() {
        offHeapStore.writeBatch(
                0, stockIds, prices, previousCloses, volumes, percentageChanges, timestamps);
    }

    // -------------------------------------------------------------------------
    // 3. Allocation and cleanup overhead (Heap vs. Off-Heap Arena)
    // -------------------------------------------------------------------------

    @Benchmark
    public void heapColumnarAllocation(Blackhole bh) {
        int[] ids = new int[datasetSize];
        double[] ltps = new double[datasetSize];
        double[] prevs = new double[datasetSize];
        long[] vols = new long[datasetSize];
        double[] pcts = new double[datasetSize];
        long[] times = new long[datasetSize];
        bh.consume(ids);
        bh.consume(ltps);
        bh.consume(prevs);
        bh.consume(vols);
        bh.consume(pcts);
        bh.consume(times);
    }

    @Benchmark
    public void offHeapStoreAllocateAndClose(Blackhole bh) {
        try (MarketDataOffHeapStore temp = MarketDataOffHeapStore.create(datasetSize)) {
            bh.consume(temp.lastTradedPricesSegment());
        }
    }

    public static void main(String[] args) throws RunnerException {
        Options opt = new OptionsBuilder()
                .include(OffHeapStorageJmhBenchmark.class.getSimpleName())
                .warmupIterations(2)
                .warmupTime(TimeValue.milliseconds(400))
                .measurementIterations(3)
                .measurementTime(TimeValue.milliseconds(400))
                .forks(1)
                .build();
        new Runner(opt).run();
    }
}
