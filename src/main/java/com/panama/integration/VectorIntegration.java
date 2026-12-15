package com.panama.integration;

// wait for person 3 worked then connected full project.

public class VectorIntegration {

    // Contract for Person 3's Vector Math Engine
    public interface VectorEngine {

        float[] add(float[] first, float[] second);

        float[] multiply(float[] first, float[] second);
    }

    private final VectorEngine vectorEngine;

    public VectorIntegration(VectorEngine vectorEngine) {
        this.vectorEngine = vectorEngine;
    }

    // Vector addition
    public float[] performAddition(
            float[] first,
            float[] second) {

        return vectorEngine.add(first, second);
    }

    // Vector multiplication
    public float[] performMultiplication(
            float[] first,
            float[] second) {

        return vectorEngine.multiply(first, second);
    }
}