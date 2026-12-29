
package com.panama.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "pricing_history",
        indexes = {
                @Index(
                        name = "idx_pricing_symbol",
                        columnList = "symbol"
                ),
                @Index(
                        name = "idx_pricing_created_at",
                        columnList = "created_at"
                )
        }
)
public class PricingHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 30)
    private String symbol;

    @Column(name = "exchange_name", length = 20)
    private String exchange;

    @Column(name = "option_type", nullable = false, length = 10)
    private String optionType;

    @Column(name = "stock_price", nullable = false)
    private Double stockPrice;

    @Column(name = "strike_price", nullable = false)
    private Double strikePrice;

    @Column(nullable = false)
    private Double volatility;

    @Column(name = "risk_free_rate", nullable = false)
    private Double riskFreeRate;

    @Column(nullable = false)
    private Double maturity;

    @Column(name = "option_price", nullable = false)
    private Double optionPrice;

    @Column(name = "execution_time_ns")
    private Long executionTimeNs;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    public PricingHistory() {
    }

    public PricingHistory(
            String symbol,
            String exchange,
            String optionType,
            Double stockPrice,
            Double strikePrice,
            Double volatility,
            Double riskFreeRate,
            Double maturity,
            Double optionPrice,
            Long executionTimeNs) {

        this.symbol = symbol;
        this.exchange = exchange;
        this.optionType = optionType;
        this.stockPrice = stockPrice;
        this.strikePrice = strikePrice;
        this.volatility = volatility;
        this.riskFreeRate = riskFreeRate;
        this.maturity = maturity;
        this.optionPrice = optionPrice;
        this.executionTimeNs = executionTimeNs;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getSymbol() {
        return symbol;
    }

    public void setSymbol(String symbol) {
        this.symbol = symbol;
    }

    public String getExchange() {
        return exchange;
    }

    public void setExchange(String exchange) {
        this.exchange = exchange;
    }

    public String getOptionType() {
        return optionType;
    }

    public void setOptionType(String optionType) {
        this.optionType = optionType;
    }

    public Double getStockPrice() {
        return stockPrice;
    }

    public void setStockPrice(Double stockPrice) {
        this.stockPrice = stockPrice;
    }

    public Double getStrikePrice() {
        return strikePrice;
    }

    public void setStrikePrice(Double strikePrice) {
        this.strikePrice = strikePrice;
    }

    public Double getVolatility() {
        return volatility;
    }

    public void setVolatility(Double volatility) {
        this.volatility = volatility;
    }

    public Double getRiskFreeRate() {
        return riskFreeRate;
    }

    public void setRiskFreeRate(Double riskFreeRate) {
        this.riskFreeRate = riskFreeRate;
    }

    public Double getMaturity() {
        return maturity;
    }

    public void setMaturity(Double maturity) {
        this.maturity = maturity;
    }

    public Double getOptionPrice() {
        return optionPrice;
    }

    public void setOptionPrice(Double optionPrice) {
        this.optionPrice = optionPrice;
    }

    public Long getExecutionTimeNs() {
        return executionTimeNs;
    }

    public void setExecutionTimeNs(Long executionTimeNs) {
        this.executionTimeNs = executionTimeNs;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
