
package com.panamamatrix.finance;

public class BlackScholesService {

    public double calculatePrice(
            double stockPrice,
            double strikePrice,
            double timeToExpiry,
            double riskFreeRate,
            double volatility,
            OptionType optionType) {

        validateInputs(
                stockPrice, strikePrice, timeToExpiry,
                riskFreeRate, volatility, optionType
        );

        if (timeToExpiry == 0.0) {
            return optionType == OptionType.CALL
                    ? Math.max(stockPrice - strikePrice, 0.0)
                    : Math.max(strikePrice - stockPrice, 0.0);
        }

        double sqrtT = Math.sqrt(timeToExpiry);

        double d1 = (
                Math.log(stockPrice / strikePrice)
                + (riskFreeRate + 0.5 * volatility * volatility)
                * timeToExpiry
        ) / (volatility * sqrtT);

        double d2 = d1 - volatility * sqrtT;

        double discount = Math.exp(-riskFreeRate * timeToExpiry);

        if (optionType == OptionType.CALL) {
            return stockPrice * NormalDistribution.cdf(d1)
                    - strikePrice * discount
                    * NormalDistribution.cdf(d2);
        }

        return strikePrice * discount
                * NormalDistribution.cdf(-d2)
                - stockPrice * NormalDistribution.cdf(-d1);
    }

    public double calculateCallPrice(
            double stockPrice,
            double strikePrice,
            double timeToExpiry,
            double riskFreeRate,
            double volatility) {

        return calculatePrice(
                stockPrice, strikePrice, timeToExpiry,
                riskFreeRate, volatility, OptionType.CALL
        );
    }

    public double calculatePutPrice(
            double stockPrice,
            double strikePrice,
            double timeToExpiry,
            double riskFreeRate,
            double volatility) {

        return calculatePrice(
                stockPrice, strikePrice, timeToExpiry,
                riskFreeRate, volatility, OptionType.PUT
        );
    }

    private void validateInputs(
            double stockPrice,
            double strikePrice,
            double timeToExpiry,
            double riskFreeRate,
            double volatility,
            OptionType optionType) {

        if (!Double.isFinite(stockPrice) || stockPrice <= 0
                || !Double.isFinite(strikePrice) || strikePrice <= 0
                || !Double.isFinite(timeToExpiry) || timeToExpiry < 0
                || !Double.isFinite(riskFreeRate)
                || !Double.isFinite(volatility) || volatility < 0
                || optionType == null) {

            throw new IllegalArgumentException(
                    "Invalid option pricing inputs"
            );
        }

        if (timeToExpiry > 0 && volatility == 0) {
            throw new IllegalArgumentException(
                    "Volatility must be positive when time to expiry is positive"
            );
        }
    }
}
