package com.panamamatrix;

import com.panamamatrix.nativebridge.NativeMathEngine;
import com.panamamatrix.vector.ScalarMathEngine;
import java.nio.file.Path;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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

    private static Path nativeLibrary() {
        String path = System.getProperty("panama.native.path");
        assumeTrue(path != null && !path.isBlank(), "Set -Dpanama.native.path to run the C integration tests");
        return Path.of(path);
    }
}
