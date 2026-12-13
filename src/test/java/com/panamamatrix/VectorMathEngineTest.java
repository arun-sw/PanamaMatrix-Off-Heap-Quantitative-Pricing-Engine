package com.panamamatrix;

import com.panamamatrix.vector.ScalarMathEngine;
import com.panamamatrix.vector.VectorMathEngine;
import jdk.incubator.vector.FloatVector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VectorMathEngineTest {
    @Test
    void matchesScalarForEmptySmallAlignedAndRemainderLengths() {
        int lanes = FloatVector.SPECIES_PREFERRED.length();
        for (int length : new int[] {0, 1, lanes - 1, lanes, lanes + 1, 3 * lanes + 1}) {
            float[] a = new float[length];
            float[] b = new float[length];
            for (int i = 0; i < length; i++) {
                a[i] = (i % 11 - 5) * 0.75f;
                b[i] = i % 7 + 0.5f;
            }
            assertArrayEquals(ScalarMathEngine.add(a, b), VectorMathEngine.add(a, b));
            assertArrayEquals(ScalarMathEngine.subtract(a, b), VectorMathEngine.subtract(a, b));
            assertArrayEquals(ScalarMathEngine.multiply(a, b), VectorMathEngine.multiply(a, b));
            assertArrayEquals(ScalarMathEngine.divide(a, b), VectorMathEngine.divide(a, b));
            assertArrayEquals(ScalarMathEngine.scale(a, -2.5f), VectorMathEngine.scale(a, -2.5f));
        }
    }

    @Test
    void preservesIeeeDivisionInVectorAndRemainder() {
        int n = FloatVector.SPECIES_PREFERRED.length() + 1;
        float[] a = new float[n];
        float[] b = new float[n];
        a[0] = 1.0f;
        b[0] = -0.0f;
        a[n - 1] = -1.0f;
        assertArrayEquals(ScalarMathEngine.divide(a, b), VectorMathEngine.divide(a, b));
    }

    @Test
    void rejectsNullAndMismatchedInputs() {
        assertThrows(IllegalArgumentException.class, () -> VectorMathEngine.add(null, new float[0]));
        assertThrows(IllegalArgumentException.class, () -> VectorMathEngine.subtract(new float[0], new float[1]));
        assertThrows(IllegalArgumentException.class, () -> VectorMathEngine.scale(null, 2));
    }
}
