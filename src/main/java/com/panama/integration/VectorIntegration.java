
package com.panama.integration;

public class VectorIntegration {

    public interface VectorEngine {

        float[] add(float[] first, float[] second);

        float[] multiply(float[] first, float[] second);
    }

    private final VectorEngine vectorEngine;

    public VectorIntegration(VectorEngine vectorEngine) {
        this.vectorEngine = vectorEngine;
    }

    public float[] performAddition(
            float[] first, float[] second) {

        return vectorEngine.add(first, second);
    }

    public float[] performMultiplication(
            float[] first, float[] second) {

        return vectorEngine.multiply(first, second);
    }
}