
package com.panamamatrix.finance;

public class OptionGreeks {

    private final double delta;
    private final double gamma;
    private final double vega;
    private final double theta;

    public OptionGreeks(
            double delta,
            double gamma,
            double vega,
            double theta) {

        this.delta = delta;
        this.gamma = gamma;
        this.vega = vega;
        this.theta = theta;
    }

    public double getDelta() {
        return delta;
    }

    public double getGamma() {
        return gamma;
    }

    public double getVega() {
        return vega;
    }

    public double getTheta() {
        return theta;
    }

    public static OptionGreeks calculate(
            double stockPrice,
            double strikePrice,
            double timeToExpiry,
            double riskFreeRate,
            double volatility,
            OptionType optionType) {

        validateInputs(
                stockPrice, strikePrice, timeToExpiry,
                volatility, optionType
        );

        if (timeToExpiry == 0.0 || volatility == 0.0) {
            throw new IllegalArgumentException(
                    "Greeks require positive time to expiry and volatility"
            );
        }

        double sqrtT = Math.sqrt(timeToExpiry);

        double d1 = (
                Math.log(stockPrice / strikePrice)
                + (riskFreeRate + 0.5 * volatility * volatility)
                * timeToExpiry
        ) / (volatility * sqrtT);

        double d2 = d1 - volatility * sqrtT;

        double density = Math.exp(-0.5 * d1 * d1)
                / Math.sqrt(2.0 * Math.PI);

        double delta;
        double gamma = density
                / (stockPrice * volatility * sqrtT);

        double vega = stockPrice * density * sqrtT;

        double theta = -(
                stockPrice * density * volatility
                / (2.0 * sqrtT)
        );

        double discountedStrike = strikePrice
                * Math.exp(-riskFreeRate * timeToExpiry);

        if (optionType == OptionType.CALL) {
            delta = NormalDistribution.cdf(d1);

            theta -= riskFreeRate * discountedStrike
                    * NormalDistribution.cdf(d2);

        } else {
            delta = NormalDistribution.cdf(d1) - 1.0;

            theta += riskFreeRate * discountedStrike
                    * NormalDistribution.cdf(-d2);
        }

        return new OptionGreeks(delta, gamma, vega, theta);
    }

    private static void validateInputs(
            double stockPrice,
            double strikePrice,
            double timeToExpiry,
            double volatility,
            OptionType optionType) {

        if (!Double.isFinite(stockPrice) || stockPrice <= 0
                || !Double.isFinite(strikePrice) || strikePrice <= 0
                || !Double.isFinite(timeToExpiry) || timeToExpiry < 0
                || !Double.isFinite(volatility) || volatility < 0
                || optionType == null) {

            throw new IllegalArgumentException(
                    "Invalid Greeks calculation inputs"
            );
        }
    }
}
