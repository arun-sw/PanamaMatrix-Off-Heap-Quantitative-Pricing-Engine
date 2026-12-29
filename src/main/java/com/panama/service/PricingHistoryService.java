
package com.panama.service;

import com.panama.entity.PricingHistory;
import com.panama.repository.PricingHistoryRepository;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class PricingHistoryService {

    private final PricingHistoryRepository pricingHistoryRepository;

    public PricingHistoryService(
            PricingHistoryRepository pricingHistoryRepository) {

        this.pricingHistoryRepository = pricingHistoryRepository;
    }

    /**
     * Saves a completed option pricing calculation.
     */
    public PricingHistory savePricingHistory(
            String symbol,
            String exchange,
            String optionType,
            double stockPrice,
            double strikePrice,
            double volatility,
            double riskFreeRate,
            double maturity,
            double optionPrice,
            long executionTimeNs) {

        PricingHistory history = new PricingHistory(
                symbol,
                exchange,
                optionType,
                stockPrice,
                strikePrice,
                volatility,
                riskFreeRate,
                maturity,
                optionPrice,
                executionTimeNs
        );

        return pricingHistoryRepository.save(history);
    }

    /**
     * Retrieves all pricing history, newest records first.
     */
    @Transactional(readOnly = true)
    public List<PricingHistory> getAllHistory() {

        return pricingHistoryRepository.findAll(
                Sort.by(Sort.Direction.DESC, "createdAt")
        );
    }

    /**
     * Retrieves pricing history for a particular stock.
     */
    @Transactional(readOnly = true)
    public List<PricingHistory> getHistoryBySymbol(String symbol) {

        if (symbol == null || symbol.isBlank()) {
            throw new IllegalArgumentException(
                    "Stock symbol cannot be empty."
            );
        }

        String cleanSymbol = symbol.trim().toUpperCase();

        return pricingHistoryRepository.findAll(
                        Sort.by(Sort.Direction.DESC, "createdAt")
                )
                .stream()
                .filter(history ->
                        history.getSymbol() != null
                                && history.getSymbol()
                                .equalsIgnoreCase(cleanSymbol))
                .toList();
    }

    /**
     * Deletes all pricing history records.
     */
    public void deleteAllHistory() {
        pricingHistoryRepository.deleteAll();
    }
}

