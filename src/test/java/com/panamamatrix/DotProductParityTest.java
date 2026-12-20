package com.panamamatrix;

import com.panamamatrix.nativebridge.NativeMathEngine;
import com.panamamatrix.vector.OffHeapVectorEngine;
import com.panamamatrix.vector.ScalarMathEngine;
import com.panamamatrix.vector.VectorMathEngine;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.nio.file.Path;
import java.util.Arrays;
import jdk.incubator.vector.FloatVector;
import org.junit.jupiter.api.Test;

import static java.lang.foreign.ValueLayout.JAVA_FLOAT;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class DotProductParityTest {
    @Test
    void javaBackendsMatchAtVectorBoundariesAndOnPartialSegments() {
        int width = FloatVector.SPECIES_PREFERRED.length();
        for (int n : new int[]{0, 1, 7, 8, 9, width - 1, width, width + 1, 137}) {
            float[] left = new float[n + 1];
            float[] right = new float[n + 1];
            for (int i = 0; i < n; i++) {
                left[i] = i % 7 - 3;
                right[i] = i % 11 - 5;
            }
            left[n] = 99_999;
            right[n] = 99_999;
            float[] a = Arrays.copyOf(left, n);
            float[] b = Arrays.copyOf(right, n);
            float expected = ScalarMathEngine.dot(a, b);
            assertEquals(expected, VectorMathEngine.dot(a, b), "heap, size " + n);
            try (Arena arena = Arena.ofConfined()) {
                MemorySegment x = arena.allocateFrom(JAVA_FLOAT, left).asReadOnly();
                MemorySegment y = arena.allocateFrom(JAVA_FLOAT, right).asReadOnly();
                assertEquals(expected, OffHeapVectorEngine.dot(x, y, n), "off-heap, size " + n);
            }
        }
    }

    @Test
    void rejectsMismatchedInputsAndOutOfRangeCounts() {
        assertThrows(IllegalArgumentException.class, () -> VectorMathEngine.dot(null, new float[0]));
        assertThrows(IllegalArgumentException.class, () -> VectorMathEngine.dot(new float[1], new float[2]));
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment a = arena.allocate(JAVA_FLOAT, 1);
            MemorySegment b = arena.allocate(JAVA_FLOAT, 2);
            assertThrows(IllegalArgumentException.class, () -> OffHeapVectorEngine.dot(a, b, -1));
            assertThrows(IllegalArgumentException.class, () -> OffHeapVectorEngine.dot(a, b, 2));
            assertThrows(IllegalArgumentException.class, () -> OffHeapVectorEngine.dot(a, b, Long.MAX_VALUE));
            assertThrows(IllegalArgumentException.class, () -> OffHeapVectorEngine.dot(null, b, 0));
        }
    }

    @Test
    void allFourBackendsAgreeOnOneMillionValuesPerInput() {
        String library = System.getProperty("panama.native.path");
        assumeTrue(library != null && !library.isBlank(), "Build the native library and set panama.native.path");
        int length = 1_000_000;
        float[] left = new float[length];
        float[] right = new float[length];
        // Each four-element block contributes 6 + 4 - 6 - 1 = 3.
        float[] aPattern = {2, -4, 3, 1};
        float[] bPattern = {3, -1, -2, -1};
        for (int i = 0; i < length; i++) {
            left[i] = aPattern[i % 4];
            right[i] = bPattern[i % 4];
        }

        float expected = 750_000f;
        assertEquals(expected, ScalarMathEngine.dot(left, right), "scalar");
        assertEquals(expected, VectorMathEngine.dot(left, right), "heap SIMD");
        try (Arena arena = Arena.ofConfined(); var nativeEngine = new NativeMathEngine(Path.of(library))) {
            MemorySegment a = arena.allocateFrom(JAVA_FLOAT, left);
            MemorySegment b = arena.allocateFrom(JAVA_FLOAT, right);
            assertEquals(expected, OffHeapVectorEngine.dot(a, b, length), "off-heap SIMD");
            assertEquals(expected, nativeEngine.dot(left, right), "native C from arrays");
            assertEquals(expected, nativeEngine.dot(a, b, length), "native C from off-heap buffers");
        }
    }
}
