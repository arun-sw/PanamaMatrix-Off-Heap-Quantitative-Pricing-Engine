package com.panamamatrix.vector;

import jdk.incubator.vector.FloatVector;
import jdk.incubator.vector.VectorOperators;
import jdk.incubator.vector.VectorSpecies;

/** Elementwise float operations using the vector width preferred by the JVM. */
public final class VectorMathEngine {
    private static final VectorSpecies<Float> SPECIES = FloatVector.SPECIES_PREFERRED;

    private VectorMathEngine() {}

    public static float[] add(float[] left, float[] right) {
        return binary(left, right, VectorOperators.ADD, (a, b) -> a + b);
    }

    public static float[] subtract(float[] left, float[] right) {
        return binary(left, right, VectorOperators.SUB, (a, b) -> a - b);
    }

    public static float[] multiply(float[] left, float[] right) {
        return binary(left, right, VectorOperators.MUL, (a, b) -> a * b);
    }

    public static float[] divide(float[] left, float[] right) {
        return binary(left, right, VectorOperators.DIV, (a, b) -> a / b);
    }

    public static float[] scale(float[] input, float factor) {
        if (input == null) {
            throw new IllegalArgumentException("Array must not be null");
        }

        float[] result = new float[input.length];
        int vectorEnd = SPECIES.loopBound(input.length);
        int i = 0;
        for (; i < vectorEnd; i += SPECIES.length()) {
            FloatVector.fromArray(SPECIES, input, i).mul(factor).intoArray(result, i);
        }
        for (; i < input.length; i++) {
            result[i] = input[i] * factor;
        }
        return result;
    }

    /** Dot product with a SIMD accumulation; reduction order can differ from scalar. */
    public static float dot(float[] left, float[] right) {
        if (left == null || right == null || left.length != right.length) {
            throw new IllegalArgumentException("Expected non-null arrays of equal length");
        }

        FloatVector sum = FloatVector.zero(SPECIES);
        int vectorEnd = SPECIES.loopBound(left.length);
        int i = 0;
        for (; i < vectorEnd; i += SPECIES.length()) {
            FloatVector a = FloatVector.fromArray(SPECIES, left, i);
            FloatVector b = FloatVector.fromArray(SPECIES, right, i);
            sum = sum.add(a.mul(b));
        }
        float result = sum.reduceLanes(VectorOperators.ADD);
        for (; i < left.length; i++) {
            result += left[i] * right[i];
        }
        return result;
    }

    private static float[] binary(float[] left, float[] right,
                                  VectorOperators.Binary operation, FloatBinary scalar) {
        if (left == null || right == null) {
            throw new IllegalArgumentException("Arrays must not be null");
        }
        if (left.length != right.length) {
            throw new IllegalArgumentException("Array lengths must match");
        }

        float[] result = new float[left.length];
        int vectorEnd = SPECIES.loopBound(left.length);
        int i = 0;
        for (; i < vectorEnd; i += SPECIES.length()) {
            FloatVector a = FloatVector.fromArray(SPECIES, left, i);
            FloatVector b = FloatVector.fromArray(SPECIES, right, i);
            a.lanewise(operation, b).intoArray(result, i);
        }
        for (; i < left.length; i++) {
            result[i] = scalar.apply(left[i], right[i]);
        }
        return result;
    }

    @FunctionalInterface
    private interface FloatBinary {
        float apply(float left, float right);
    }
}
