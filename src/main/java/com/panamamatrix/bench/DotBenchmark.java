package com.panamamatrix.bench;

import com.panamamatrix.vector.OffHeapVectorEngine;
import com.panamamatrix.vector.ScalarMathEngine;
import com.panamamatrix.vector.VectorMathEngine;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.*;

import static java.lang.foreign.ValueLayout.JAVA_FLOAT;

@State(Scope.Thread)
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 4, time = 1)
@Fork(value = 1, jvmArgsAppend = {"--add-modules=jdk.incubator.vector"})
public class DotBenchmark {
    @Param({"1024", "1000003"}) public int size;
    private float[] left;
    private float[] right;
    private Arena arena;
    private MemorySegment leftSegment;
    private MemorySegment rightSegment;

    @Setup(Level.Trial)
    public void setup() {
        var random = new Random(111);
        left = new float[size];
        right = new float[size];
        for (int i = 0; i < size; i++) {
            left[i] = random.nextFloat();
            right[i] = random.nextFloat();
        }
        arena = Arena.ofConfined();
        leftSegment = arena.allocateFrom(JAVA_FLOAT, left);
        rightSegment = arena.allocateFrom(JAVA_FLOAT, right);
    }

    @TearDown(Level.Trial) public void close() { arena.close(); }

    @Benchmark public float scalarDot() { return ScalarMathEngine.dot(left, right); }
    @Benchmark public float vectorDot() { return VectorMathEngine.dot(left, right); }
    @Benchmark public float offHeapDot() { return OffHeapVectorEngine.dot(leftSegment, rightSegment, size); }
}
