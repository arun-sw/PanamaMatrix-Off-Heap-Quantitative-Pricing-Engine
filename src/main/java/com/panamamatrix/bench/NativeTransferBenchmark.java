package com.panamamatrix.bench;

import com.panamamatrix.nativebridge.NativeMathEngine;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.nio.file.Path;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.*;

import static java.lang.foreign.ValueLayout.JAVA_FLOAT;

/** Measures the data-transfer cost of two routes to the same C dot product. */
@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 4, time = 1)
@Fork(value = 1, jvmArgsAppend = {"--enable-native-access=ALL-UNNAMED"})
public class NativeTransferBenchmark {
    @Param({"1024", "1000003"}) public int size;
    @Param({"target/native/libpanama_math.so"}) public String libraryPath;

    private float[] left;
    private float[] right;
    private Arena arena;
    private MemorySegment leftSegment;
    private MemorySegment rightSegment;
    private NativeMathEngine engine;

    @Setup(Level.Trial)
    public void setup() {
        var random = new Random(111);
        left = new float[size];
        right = new float[size];
        for (int i = 0; i < size; i++) {
            left[i] = random.nextFloat();
            right[i] = random.nextFloat();
        }
        try {
            engine = new NativeMathEngine(Path.of(libraryPath));
            arena = Arena.ofConfined();
            leftSegment = arena.allocateFrom(JAVA_FLOAT, left);
            rightSegment = arena.allocateFrom(JAVA_FLOAT, right);
            // Both routes invoke the same kernel on identical data.
            if (Float.floatToIntBits(engine.dot(left, right))
                    != Float.floatToIntBits(engine.dot(leftSegment, rightSegment, size))) {
                throw new IllegalStateException("Native dot products disagree");
            }
        } catch (RuntimeException | Error failure) {
            close();
            throw failure;
        }
    }

    /** Includes native allocation and copying of both input arrays on each call. */
    @Benchmark
    public float copyArrays() {
        return engine.dot(left, right);
    }

    /** Reuses preallocated native buffers, measuring the direct call. */
    @Benchmark
    public float reuseOffHeap() {
        return engine.dot(leftSegment, rightSegment, size);
    }

    @TearDown(Level.Trial)
    public void close() {
        try {
            if (arena != null) {
                arena.close();
                arena = null;
            }
        } finally {
            if (engine != null) {
                engine.close();
                engine = null;
            }
        }
    }
}
