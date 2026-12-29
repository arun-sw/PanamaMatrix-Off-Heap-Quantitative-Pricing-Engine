
package com.panama.repository;

import com.panama.entity.Stock;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StockRepository extends JpaRepository<Stock, Long> {

    /**
     * Find a stock using its symbol.
     */
    Optional<Stock> findBySymbolIgnoreCase(String symbol);

    /**
     * Find a stock using symbol and exchange.
     */
    Optional<Stock> findBySymbolIgnoreCaseAndExchangeIgnoreCase(
            String symbol,
            String exchange
    );

    /**
     * Find all stocks belonging to an exchange.
     */
    List<Stock> findByExchangeIgnoreCase(String exchange);

    /**
     * Find all active stocks.
     */
    List<Stock> findByActiveTrue();

    /**
     * Find active stocks belonging to an exchange.
     */
    List<Stock> findByExchangeIgnoreCaseAndActiveTrue(
            String exchange
    );

    /**
     * Check whether a stock already exists.
     */
    boolean existsBySymbolIgnoreCaseAndExchangeIgnoreCase(
            String symbol,
            String exchange
    );

    /**
     * Count stocks belonging to an exchange.
     */
    long countByExchangeIgnoreCase(String exchange);

    /**
     * Delete a stock using symbol and exchange.
     */
    long deleteBySymbolIgnoreCaseAndExchangeIgnoreCase(
            String symbol,
            String exchange
    );
}
