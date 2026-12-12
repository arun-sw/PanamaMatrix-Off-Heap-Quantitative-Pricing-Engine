
package com.panamamatrix.finance;

import java.util.Random;

public class MonteCarloService {

    public double calculatePrice(
            double stockPrice,
            double strikePrice,
            double timeToExpiry,
            double riskFreeRate,
            double volatility,
            int simulations,
            OptionType optionType,
            long seed) {

        validateInputs(
                stockPrice,
                strikePrice,
                timeToExpiry,
                volatility,
                simulations,
                optionType
        );

        Random random = new Random(seed);

        double[] finalStockPrices = new double[simulations];

        double drift = (riskFreeRate
                - 0.5 * volatility * volatility)
                * timeToExpiry;

        double diffusion = volatility
                * Math.sqrt(timeToExpiry);

        for (int i = 0; i < simulations; i++) {

            double randomValue = random.nextGaussian();

            finalStockPrices[i] = stockPrice
                    * Math.exp(drift + diffusion * randomValue);
        }

        double totalPayoff = 0.0;

        for (int i = 0; i < simulations; i++) {

            double payoff;

            if (optionType == OptionType.CALL) {
                payoff = Math.max(
                        finalStockPrices[i] - strikePrice, 0.0
                );
            } else {
                payoff = Math.max(
                        strikePrice - finalStockPrices[i], 0.0
                );
            }

            totalPayoff += payoff;
        }

        double averagePayoff = totalPayoff / simulations;

        return averagePayoff
                * Math.exp(-riskFreeRate * timeToExpiry);
    }

    private void validateInputs(
            double stockPrice,
            double strikePrice,
            double timeToExpiry,
            double volatility,
            int simulations,
            OptionType optionType) {

        if (!Double.isFinite(stockPrice) || stockPrice <= 0
                || !Double.isFinite(strikePrice) || strikePrice <= 0
                || !Double.isFinite(timeToExpiry) || timeToExpiry < 0
                || !Double.isFinite(volatility) || volatility < 0
                || simulations <= 0
                || optionType == null) {

            throw new IllegalArgumentException(
                    "Invalid Monte Carlo simulation inputs"
            );
        }
    }
}
