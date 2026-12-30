
package com.panama.integration;

import org.springframework.stereotype.Component;

@Component
public class VectorIntegration {

    /**
     * Performs element-wise vector addition.
     */
    public float[] performAddition(
            float[] first,
            float[] second) {

        validateVectors(first, second);

        float[] result = new float[first.length];

        for (int i = 0; i < first.length; i++) {
            result[i] = first[i] + second[i];
        }

        return result;
    }

    /**
     * Performs element-wise vector multiplication.
     */
    public float[] performMultiplication(
            float[] first,
            float[] second) {

        validateVectors(first, second);

        float[] result = new float[first.length];

        for (int i = 0; i < first.length; i++) {
            result[i] = first[i] * second[i];
        }

        return result;
    }

    /**
     * Calculates the sum of all vector elements.
     */
    public float calculateSum(float[] values) {

        validateVector(values);

        float sum = 0.0f;

        for (float value : values) {
            sum += value;
        }

        return sum;
    }

    /**
     * Calculates the average of vector elements.
     */
    public double calculateAverage(float[] values) {

        validateVector(values);

        if (values.length == 0) {
            throw new IllegalArgumentException(
                    "Vector cannot be empty."
            );
        }

        return calculateSum(values) / values.length;
    }

    /**
     * Calculates the dot product of two vectors.
     */
    public double calculateDotProduct(
            float[] first,
            float[] second) {

        validateVectors(first, second);

        double result = 0.0;

        for (int i = 0; i < first.length; i++) {
            result += (double) first[i] * second[i];
        }

        return result;
    }

    private void validateVectors(
            float[] first,
            float[] second) {

        validateVector(first);
        validateVector(second);

        if (first.length != second.length) {
            throw new IllegalArgumentException(
                    "Both vectors must have the same length."
            );
        }
    }

    private void validateVector(float[] values) {

        if (values == null) {
            throw new IllegalArgumentException(
                    "Vector cannot be null."
            );
        }

        for (float value : values) {
            if (!Float.isFinite(value)) {
                throw new IllegalArgumentException(
                        "Vector elements must be finite."
                );
            }
        }
    }
}
