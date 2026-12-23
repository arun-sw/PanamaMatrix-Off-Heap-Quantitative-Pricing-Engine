package com.panamamatrix;

import com.panamamatrix.nativebridge.NativeMathEngine;
import com.panamamatrix.vector.OffHeapVectorEngine;
import com.panamamatrix.vector.ScalarMathEngine;
import com.panamamatrix.vector.VectorMathEngine;
import java.lang.foreign.Arena;
import java.nio.file.Path;
import java.util.Random;
import org.junit.jupiter.api.Test;

import static java.lang.foreign.ValueLayout.JAVA_FLOAT;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class FractionalDotProductTest {
    @Test
    void allRoutesAgreeWithDoublePrecisionReferenceForFractionalInputs() {
        String library = System.getProperty("panama.native.path");
        assumeTrue(library != null && !library.isBlank(), "Set panama.native.path");
        var random = new Random(2026);
        try (var engine = new NativeMathEngine(Path.of(library))) {
            for (int size : new int[]{7, 8, 9, 1_024, 10_003}) {
                float[] left = new float[size];
                float[] right = new float[size];
                double reference = 0;
                double absoluteProducts = 0;
                for (int i = 0; i < size; i++) {
                    left[i] = random.nextFloat() * 2f - 1f;
                    right[i] = random.nextFloat() * 2f - 1f;
                    double product = (double) left[i] * right[i];
                    reference += product;
                    absoluteProducts += Math.abs(product);
                }
                // Conservative fixture tolerance for different single-precision
                // accumulation orders; not a general financial accuracy guarantee.
                double tolerance = Math.max(1e-6, absoluteProducts * 1e-5);
                assertEquals(reference, ScalarMathEngine.dot(left, right), tolerance);
                assertEquals(reference, VectorMathEngine.dot(left, right), tolerance);
                assertEquals(reference, engine.dot(left, right), tolerance);
                try (var arena = Arena.ofConfined()) {
                    var a = arena.allocateFrom(JAVA_FLOAT, left).asReadOnly();
                    var b = arena.allocateFrom(JAVA_FLOAT, right).asReadOnly();
                    assertEquals(reference, OffHeapVectorEngine.dot(a, b, size), tolerance);
                    assertEquals(reference, engine.dot(a, b, size), tolerance);
                    assertArrayEquals(left, a.toArray(JAVA_FLOAT));
                    assertArrayEquals(right, b.toArray(JAVA_FLOAT));
                }
            }
        }
    }
}
