package com.panamamatrix.memory.market;

/**
 * Immutable snapshot of numerical market data fields stored off-heap for a single stock slot.
 *
 * @param stockId              non-negative stock identifier
 * @param lastTradedPrice      last traded price (simulated or market feed), finite and &gt;= 0
 * @param previousClose        previous session closing price, finite and &gt;= 0
 * @param volume               cumulative traded share volume, &gt;= 0
 * @param percentageChange     percentage change relative to previous close, finite
 * @param timestampEpochMillis quote timestamp in epoch milliseconds, &gt;= 0
 */
public record MarketDataRecord(
        int stockId,
        double lastTradedPrice,
        double previousClose,
        long volume,
        double percentageChange,
        long timestampEpochMillis) {

    public MarketDataRecord {
        validateFields(
                stockId, lastTradedPrice, previousClose, volume, percentageChange, timestampEpochMillis);
    }

    /**
     * Creates a {@link MarketDataRecord} computing {@code percentageChange} automatically from
     * {@code lastTradedPrice} and {@code previousClose}.
     */
    public static MarketDataRecord of(
            int stockId,
            double lastTradedPrice,
            double previousClose,
            long volume,
            long timestampEpochMillis) {
        double pctChange = computePercentageChange(lastTradedPrice, previousClose);
        return new MarketDataRecord(
                stockId, lastTradedPrice, previousClose, volume, pctChange, timestampEpochMillis);
    }

    /**
     * Computes percentage change {@code ((lastTradedPrice - previousClose) / previousClose) * 100.0},
     * returning {@code 0.0} when {@code previousClose == 0.0}.
     */
    public static double computePercentageChange(double lastTradedPrice, double previousClose) {
        validateNonNegativeFinite(lastTradedPrice, "Last traded price");
        validateNonNegativeFinite(previousClose, "Previous close");
        if (previousClose == 0.0) {
            return 0.0;
        }
        return ((lastTradedPrice - previousClose) / previousClose) * 100.0;
    }

    static void validateFields(
            int stockId,
            double lastTradedPrice,
            double previousClose,
            long volume,
            double percentageChange,
            long timestampEpochMillis) {
        if (stockId < 0) {
            throw new IllegalArgumentException("Stock identifier must be non-negative, got: " + stockId);
        }
        validateNonNegativeFinite(lastTradedPrice, "Last traded price");
        validateNonNegativeFinite(previousClose, "Previous close");
        if (volume < 0L) {
            throw new IllegalArgumentException("Trading volume must be non-negative, got: " + volume);
        }
        if (!Double.isFinite(percentageChange)) {
            throw new IllegalArgumentException(
                    "Percentage change must be finite, got: " + percentageChange);
        }
        if (timestampEpochMillis < 0L) {
            throw new IllegalArgumentException(
                    "Timestamp must be non-negative epoch millis, got: " + timestampEpochMillis);
        }
    }

    static void validateNonNegativeFinite(double value, String label) {
        if (!Double.isFinite(value) || value < 0.0) {
            throw new IllegalArgumentException(label + " must be finite and >= 0, got: " + value);
        }
    }
}
