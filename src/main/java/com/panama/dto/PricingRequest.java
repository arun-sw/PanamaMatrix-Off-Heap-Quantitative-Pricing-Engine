<<<<<<< HEAD

package com.panama.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

=======
package com.panama.dto;

>>>>>>> e2c5bf3c75f71c65bdf1abe22000bf4f103ec431
public class PricingRequest {

    private double stockPrice;
    private double strikePrice;
<<<<<<< HEAD

    @JsonAlias("riskFreeRate")
    private double interestRate;

=======
    private double interestRate;
>>>>>>> e2c5bf3c75f71c65bdf1abe22000bf4f103ec431
    private double volatility;
    private double timeToMaturity;

    public double getStockPrice() {
        return stockPrice;
    }

    public void setStockPrice(double stockPrice) {
        this.stockPrice = stockPrice;
    }

    public double getStrikePrice() {
        return strikePrice;
    }

    public void setStrikePrice(double strikePrice) {
        this.strikePrice = strikePrice;
    }

    public double getInterestRate() {
        return interestRate;
    }

    public void setInterestRate(double interestRate) {
        this.interestRate = interestRate;
    }

    public double getVolatility() {
        return volatility;
    }

    public void setVolatility(double volatility) {
        this.volatility = volatility;
    }

    public double getTimeToMaturity() {
        return timeToMaturity;
    }

    public void setTimeToMaturity(double timeToMaturity) {
        this.timeToMaturity = timeToMaturity;
    }
<<<<<<< HEAD
}
=======
}
>>>>>>> e2c5bf3c75f71c65bdf1abe22000bf4f103ec431
