
package com.panama.repository;

import com.panama.entity.PricingHistory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PricingHistoryRepository
        extends JpaRepository<PricingHistory, Long> {

    /**
     * Find all pricing history records for a stock symbol.
     */
    List<PricingHistory> findBySymbolIgnoreCaseOrderByCreatedAtDesc(
            String symbol
    );

    /**
     * Find pricing history by stock symbol and exchange.
     */
    List<PricingHistory> findBySymbolIgnoreCaseAndExchangeIgnoreCaseOrderByCreatedAtDesc(
            String symbol,
            String exchange
    );

    /**
     * Find pricing history by option type.
     */
    List<PricingHistory> findByOptionTypeIgnoreCaseOrderByCreatedAtDesc(
            String optionType
    );

    /**
     * Find the latest pricing record for a stock.
     */
    List<PricingHistory> findTop10BySymbolIgnoreCaseOrderByCreatedAtDesc(
            String symbol
    );

    /**
     * Count pricing records for a particular stock.
     */
    long countBySymbolIgnoreCase(String symbol);

    /**
     * Delete pricing history for a particular stock.
     */
    long deleteBySymbolIgnoreCase(String symbol);

    /**
     * Retrieve the latest pricing history records.
     */
    @Query("""
            SELECT p FROM PricingHistory p
            ORDER BY p.createdAt DESC
            """)
    List<PricingHistory> findLatestHistory();

    /**
     * Retrieve pricing history for a stock and exchange.
     */
    @Query("""
            SELECT p FROM PricingHistory p
            WHERE UPPER(p.symbol) = UPPER(:symbol)
              AND UPPER(p.exchange) = UPPER(:exchange)
            ORDER BY p.createdAt DESC
            """)
    List<PricingHistory> findByStockAndExchange(
            @Param("symbol") String symbol,
            @Param("exchange") String exchange
    );
}
