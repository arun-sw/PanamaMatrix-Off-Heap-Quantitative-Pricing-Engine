
package com.panamamatrix.finance;

public final class NormalDistribution {

    private NormalDistribution() {
    }

    public static double cdf(double x) {
        double absX = Math.abs(x);

        double t = 1.0 / (1.0 + 0.2316419 * absX);

        double polynomial = t * (
                0.319381530
                + t * (-0.356563782
                + t * (1.781477937
                + t * (-1.821255978
                + t * 1.330274429)))
        );

        double density = Math.exp(-0.5 * absX * absX)
                / Math.sqrt(2.0 * Math.PI);

        double result = 1.0 - density * polynomial;

        return x >= 0 ? result : 1.0 - result;
    }
}
