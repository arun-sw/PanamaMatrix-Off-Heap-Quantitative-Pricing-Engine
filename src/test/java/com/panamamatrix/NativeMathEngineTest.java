package com.panamamatrix;

import com.panamamatrix.nativebridge.NativeMathEngine;
import com.panamamatrix.vector.OffHeapVectorEngine;
import com.panamamatrix.vector.ScalarMathEngine;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.nio.file.Path;
import java.util.Random;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static java.lang.foreign.ValueLayout.JAVA_FLOAT;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class NativeMathEngineTest {
    @Test
    void addUsesTheNativeDoubleAbi() {
        try (var engine = new NativeMathEngine(nativeLibrary())) {
            assertEquals(4.75, engine.add(2.5, 2.25));
        }
    }

    @Test
    void dotAndScaleMatchScalarWithoutChangingInputs() {
        try (var engine = new NativeMathEngine(nativeLibrary())) {
            var random = new Random(19);
            for (int length : new int[]{0, 1, 17, 10_003}) {
                float[] left = new float[length];
                float[] right = new float[length];
                for (int i = 0; i < length; i++) {
                    left[i] = random.nextInt(-16, 17) / 16.0f;
                    right[i] = random.nextInt(-16, 17) / 16.0f;
                }
                float[] original = left.clone();
                assertEquals(ScalarMathEngine.dot(left, right), engine.dot(left, right));
                assertArrayEquals(ScalarMathEngine.scale(left, -2.25f), engine.scale(left, -2.25f));
                assertArrayEquals(original, left);
            }
        }
    }

    @Test
    void validatesInputsAndRejectsCallsAfterClose() {
        var engine = new NativeMathEngine(nativeLibrary());
        try (engine) {
            assertThrows(IllegalArgumentException.class, () -> engine.dot(null, new float[0]));
            assertThrows(IllegalArgumentException.class, () -> engine.dot(new float[0], new float[1]));
            assertThrows(IllegalArgumentException.class, () -> engine.scale(null, 2));
        }
        assertDoesNotThrow(engine::close);
        assertThrows(IllegalStateException.class, () -> engine.add(1, 2));
        assertThrows(IllegalStateException.class, () -> engine.dot(new float[0], new float[0]));
        assertThrows(IllegalStateException.class, () -> engine.scale(new float[0], 2));
    }

    @Test
    void reportsMissingLibrary(@TempDir Path directory) {
        var failure = assertThrows(IllegalArgumentException.class,
                () -> new NativeMathEngine(directory.resolve("nonexistent")));
        assertTrue(failure.getMessage().contains("Native library not found"));
    }

    @Test
    void nativeDotReadsOnlyTheRequestedFloatsFromCallerOwnedBuffers() {
        try (var arena = Arena.ofConfined(); var engine = new NativeMathEngine(nativeLibrary())) {
            var left = arena.allocateFrom(JAVA_FLOAT, 100f, 2f, -4f, 100f).asSlice(Float.BYTES);
            var right = arena.allocateFrom(JAVA_FLOAT, 3f, -1f, 100f);
            assertEquals(0f, engine.dot(left, right, 0));
            assertEquals(10f, engine.dot(left.asReadOnly(), right.asReadOnly(), 2));
            assertArrayEquals(new float[]{2f, -4f, 100f}, left.toArray(JAVA_FLOAT));
            assertArrayEquals(new float[]{3f, -1f, 100f}, right.toArray(JAVA_FLOAT));
        }
    }

    @Test
    void nativeDotRejectsInvalidBuffersBeforeCallingC() {
        try (var arena = Arena.ofConfined(); var engine = new NativeMathEngine(nativeLibrary())) {
            var input = arena.allocate(JAVA_FLOAT, 2);
            assertThrows(IllegalArgumentException.class, () -> engine.dot(input, input, -1));
            assertThrows(IllegalArgumentException.class, () -> engine.dot(input, input, 3));
            assertThrows(IllegalArgumentException.class, () -> engine.dot(null, input, 1));
            assertThrows(IllegalArgumentException.class,
                    () -> engine.dot(MemorySegment.ofArray(new float[2]), input, 1));
            assertThrows(IllegalArgumentException.class, () -> engine.dot(input.asSlice(1), input, 1));
            MemorySegment closed;
            try (var other = Arena.ofConfined()) {
                closed = other.allocate(JAVA_FLOAT, 1);
            }
            assertThrows(IllegalStateException.class, () -> engine.dot(closed, input, 1));
            engine.close();
            assertThrows(IllegalStateException.class, () -> engine.dot(input, input, 1));
        }
    }

    @Test
    void sharedEngineAcceptsSharedBuffersFromDifferentThreads() throws Exception {
        try (var arena = Arena.ofShared(); var engine = new NativeMathEngine(nativeLibrary());
             var workers = Executors.newFixedThreadPool(2)) {
            var left = arena.allocateFrom(JAVA_FLOAT, 2f, -4f, 7f).asReadOnly();
            var right = arena.allocateFrom(JAVA_FLOAT, 3f, -1f, 5f).asReadOnly();
            var dot = workers.submit(() -> engine.dot(left, right, 3));
            var scale = workers.submit(() -> engine.scale(new float[]{2f, -4f, 7f}, -2f));
            assertEquals(45f, dot.get(5, TimeUnit.SECONDS));
            assertArrayEquals(new float[]{-4f, 8f, -14f}, scale.get(5, TimeUnit.SECONDS));
            assertArrayEquals(new float[]{2f, -4f, 7f}, left.toArray(JAVA_FLOAT));
        }
    }

    @Test
    void confinedBuffersCannotBePassedToCFromAnotherThread() throws Exception {
        try (var arena = Arena.ofConfined(); var engine = new NativeMathEngine(nativeLibrary());
             var worker = Executors.newSingleThreadExecutor()) {
            var values = arena.allocateFrom(JAVA_FLOAT, 2f, -4f);
            var rejected = worker.submit(() -> engine.dot(values, values, 2));
            var failure = assertThrows(ExecutionException.class,
                    () -> rejected.get(5, TimeUnit.SECONDS));
            assertInstanceOf(IllegalArgumentException.class, failure.getCause());
            // The owning thread can still use the same engine and memory.
            assertEquals(20f, engine.dot(values, values, 2));
        }
    }

    @Test
    void reusedNativeBuffersReflectNewBatchesAndIgnoreUnusedCapacity() {
        // Keep the same allocations and bridge open across all batches, including
        // a short final batch. Nonzero sentinels expose an incorrect fixed count.
        int capacity = 17;
        try (var arena = Arena.ofConfined(); var engine = new NativeMathEngine(nativeLibrary())) {
            var left = arena.allocate(JAVA_FLOAT, capacity);
            var right = arena.allocate(JAVA_FLOAT, capacity);
            var leftView = left.asReadOnly();
            var rightView = right.asReadOnly();
            int batch = 0;
            for (int count : new int[]{17, 8, 0, 9, 1, 17}) {
                batch++;
                float[] a = new float[count];
                float[] b = new float[count];
                for (int i = 0; i < capacity; i++) {
                    float x = i < count ? batch * 3f - i : 123f;
                    float y = i < count ? i % 5 - batch : -321f;
                    left.setAtIndex(JAVA_FLOAT, i, x);
                    right.setAtIndex(JAVA_FLOAT, i, y);
                    if (i < count) {
                        a[i] = x;
                        b[i] = y;
                    }
                }

                float expected = ScalarMathEngine.dot(a, b);
                var originalLeft = left.toArray(JAVA_FLOAT);
                var originalRight = right.toArray(JAVA_FLOAT);
                assertEquals(expected, engine.dot(leftView, rightView, count),
                        "native C, batch " + batch);
                assertEquals(expected, OffHeapVectorEngine.dot(leftView, rightView, count),
                        "off-heap SIMD, batch " + batch);
                assertArrayEquals(originalLeft, left.toArray(JAVA_FLOAT));
                assertArrayEquals(originalRight, right.toArray(JAVA_FLOAT));
            }
        }
    }

    @Test
    void nativeScaleWritesOnlyRequestedFloatsAndSupportsInPlaceScaling() {
        try (var arena = Arena.ofConfined(); var engine = new NativeMathEngine(nativeLibrary())) {
            var input = arena.allocateFrom(JAVA_FLOAT, 99f, 2f, -4f, 7f, 99f);
            var output = arena.allocateFrom(JAVA_FLOAT, -999f, -999f, -999f, -999f, -999f);
            var source = input.asSlice(Float.BYTES);
            var destination = output.asSlice(Float.BYTES);
            engine.scale(source.asReadOnly(), destination, 0, 2f);
            assertArrayEquals(new float[]{-999f, -999f, -999f, -999f, -999f},
                    output.toArray(JAVA_FLOAT));
            engine.scale(source.asReadOnly(), destination, 3, -2f);
            assertArrayEquals(new float[]{-999f, -4f, 8f, -14f, -999f}, output.toArray(JAVA_FLOAT));
            assertArrayEquals(new float[]{99f, 2f, -4f, 7f, 99f}, input.toArray(JAVA_FLOAT));

            engine.scale(destination.asReadOnly(), destination, 3, 0.5f);
            assertArrayEquals(new float[]{-999f, -2f, 4f, -7f, -999f}, output.toArray(JAVA_FLOAT));

            // Both views share an allocation but the two used ranges are disjoint.
            var shared = arena.allocateFrom(JAVA_FLOAT, 2f, 3f, 0f, 0f);
            engine.scale(shared, shared.asSlice(2L * Float.BYTES), 2, 2f);
            assertArrayEquals(new float[]{2f, 3f, 4f, 6f}, shared.toArray(JAVA_FLOAT));
        }
    }

    @Test
    void nativeScaleRejectsUnsafeBuffersWithoutMutatingDestination() {
        try (var arena = Arena.ofConfined(); var engine = new NativeMathEngine(nativeLibrary())) {
            var input = arena.allocateFrom(JAVA_FLOAT, 2f, 3f, 4f, 5f);
            var output = arena.allocateFrom(JAVA_FLOAT, -99f, -99f, -99f, -99f);
            assertThrows(IllegalArgumentException.class, () -> engine.scale(input, output, -1, 2f));
            assertThrows(IllegalArgumentException.class, () -> engine.scale(input, output, 5, 2f));
            assertThrows(IllegalArgumentException.class, () -> engine.scale(null, output, 1, 2f));
            assertThrows(IllegalArgumentException.class, () -> engine.scale(input, null, 1, 2f));
            assertThrows(IllegalArgumentException.class,
                    () -> engine.scale(input, output.asReadOnly(), 1, 2f));
            assertThrows(IllegalArgumentException.class,
                    () -> engine.scale(input, output.asSlice(1), 1, 2f));
            assertThrows(IllegalArgumentException.class,
                    () -> engine.scale(MemorySegment.ofArray(new float[4]), output, 1, 2f));
            assertThrows(IllegalArgumentException.class,
                    () -> engine.scale(input, MemorySegment.ofArray(new float[4]), 1, 2f));
            assertThrows(IllegalArgumentException.class,
                    () -> engine.scale(input, input.asSlice(Float.BYTES), 3, 2f));
            assertThrows(IllegalArgumentException.class,
                    () -> engine.scale(input.asSlice(Float.BYTES), input, 3, 2f));
            MemorySegment closed;
            try (var other = Arena.ofConfined()) {
                closed = other.allocate(JAVA_FLOAT, 4);
            }
            assertThrows(IllegalStateException.class, () -> engine.scale(input, closed, 1, 2f));
            assertArrayEquals(new float[]{2f, 3f, 4f, 5f}, input.toArray(JAVA_FLOAT));
            assertArrayEquals(new float[]{-99f, -99f, -99f, -99f}, output.toArray(JAVA_FLOAT));

            engine.close();
            assertThrows(IllegalStateException.class, () -> engine.scale(input, output, 1, 2f));
        }
    }

    private static Path nativeLibrary() {
        String path = System.getProperty("panama.native.path");
        assumeTrue(path != null && !path.isBlank(), "Set -Dpanama.native.path to run the C integration tests");
        return Path.of(path);
    }
}
