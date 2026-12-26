package com.panamamatrix;

import com.panamamatrix.vector.OffHeapVectorEngine;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

import static java.lang.foreign.ValueLayout.JAVA_FLOAT;
import static org.junit.jupiter.api.Assertions.*;

class OffHeapVectorEngineTest {
    private static final float GUARD = -999f;

    @Test
    void elementwiseOperationsRespectVectorBoundariesAndGuardValues() {
        // Includes empty input, full 256-bit float vectors and scalar tails.
        for (int count : new int[]{0, 1, 7, 8, 9, 15, 16, 17, 65}) {
            float[] left = new float[count + 2];
            float[] right = new float[count + 2];
            float[] guards = new float[count + 2];
            Arrays.fill(guards, GUARD);
            for (int i = 0; i < count; i++) {
                left[i + 1] = i % 13 - 6;
                right[i + 1] = i % 7 - 3;
            }
            left[0] = left[count + 1] = GUARD;
            right[0] = right[count + 1] = GUARD;

            try (Arena arena = Arena.ofConfined()) {
                var a = arena.allocateFrom(JAVA_FLOAT, left);
                var b = arena.allocateFrom(JAVA_FLOAT, right);
                var x = a.asSlice(Float.BYTES).asReadOnly();
                var y = b.asSlice(Float.BYTES).asReadOnly();
                for (int operation = 0; operation < 3; operation++) {
                    var output = arena.allocateFrom(JAVA_FLOAT, guards);
                    var destination = output.asSlice(Float.BYTES);
                    switch (operation) {
                        case 0 -> OffHeapVectorEngine.add(x, y, destination, count);
                        case 1 -> OffHeapVectorEngine.multiply(x, y, destination, count);
                        case 2 -> OffHeapVectorEngine.scale(x, destination, count, -2f);
                        default -> throw new AssertionError("Unexpected operation");
                    }
                    float[] expected = guards.clone();
                    for (int i = 1; i <= count; i++) {
                        expected[i] = switch (operation) {
                            case 0 -> left[i] + right[i];
                            case 1 -> left[i] * right[i];
                            case 2 -> left[i] * -2f;
                            default -> throw new AssertionError("Unexpected operation");
                        };
                    }
                    assertArrayEquals(expected, output.toArray(JAVA_FLOAT),
                            "operation " + operation + ", count " + count);
                }
                assertArrayEquals(left, a.toArray(JAVA_FLOAT));
                assertArrayEquals(right, b.toArray(JAVA_FLOAT));
            }
        }
    }

    @Test
    void invalidCountsAndUndersizedBuffersAreRejectedBeforeWriting() {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment left = arena.allocateFrom(JAVA_FLOAT, 2f, 3f);
            MemorySegment right = arena.allocateFrom(JAVA_FLOAT, 4f, 5f);
            MemorySegment output = arena.allocateFrom(JAVA_FLOAT, GUARD, GUARD);
            assertThrows(IllegalArgumentException.class,
                    () -> OffHeapVectorEngine.add(left, right, output, -1));
            assertThrows(IllegalArgumentException.class,
                    () -> OffHeapVectorEngine.add(left, right, output, 3));
            assertThrows(IllegalArgumentException.class,
                    () -> OffHeapVectorEngine.multiply(left, right.asSlice(0, Float.BYTES), output, 2));
            assertThrows(IllegalArgumentException.class,
                    () -> OffHeapVectorEngine.multiply(left, right, output.asSlice(0, Float.BYTES), 2));
            assertThrows(IllegalArgumentException.class,
                    () -> OffHeapVectorEngine.scale(left, output, -1, 2f));
            assertThrows(IllegalArgumentException.class,
                    () -> OffHeapVectorEngine.scale(left, output, 3, 2f));
            assertArrayEquals(new float[]{GUARD, GUARD}, output.toArray(JAVA_FLOAT));
        }
    }
}
