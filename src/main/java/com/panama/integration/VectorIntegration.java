<<<<<<< HEAD

package com.panama.integration;

public class VectorIntegration {

=======
package com.panama.integration;

// wait for person 3 worked then connected full project.

public class VectorIntegration {

    // Contract for Person 3's Vector Math Engine
>>>>>>> e2c5bf3c75f71c65bdf1abe22000bf4f103ec431
    public interface VectorEngine {

        float[] add(float[] first, float[] second);

        float[] multiply(float[] first, float[] second);
    }

    private final VectorEngine vectorEngine;

    public VectorIntegration(VectorEngine vectorEngine) {
        this.vectorEngine = vectorEngine;
    }

<<<<<<< HEAD
    public float[] performAddition(
            float[] first, float[] second) {
=======
    // Vector addition
    public float[] performAddition(
            float[] first,
            float[] second) {
>>>>>>> e2c5bf3c75f71c65bdf1abe22000bf4f103ec431

        return vectorEngine.add(first, second);
    }

<<<<<<< HEAD
    public float[] performMultiplication(
            float[] first, float[] second) {
=======
    // Vector multiplication
    public float[] performMultiplication(
            float[] first,
            float[] second) {
>>>>>>> e2c5bf3c75f71c65bdf1abe22000bf4f103ec431

        return vectorEngine.multiply(first, second);
    }
}