
-- ============================================================
-- PanamaMatrix - Off-Heap Quantitative Pricing Engine
-- Database: MySQL 8.0+
-- ============================================================

CREATE DATABASE IF NOT EXISTS panamamatrix
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE panamamatrix;


-- ============================================================
-- TABLE 1: STOCKS
-- Stores NSE, BSE and NASDAQ stock information
-- ============================================================

CREATE TABLE IF NOT EXISTS stocks (

                                      id BIGINT NOT NULL AUTO_INCREMENT,

                                      symbol VARCHAR(30) NOT NULL,

    company_name VARCHAR(150),

    exchange_name VARCHAR(20) NOT NULL,

    current_price DOUBLE,

    currency VARCHAR(10),

    active BOOLEAN NOT NULL DEFAULT TRUE,

    created_at DATETIME(6) NOT NULL,

    updated_at DATETIME(6),

    PRIMARY KEY (id),

    INDEX idx_stock_symbol_exchange (
                                        symbol,
                                        exchange_name
                                    )

    ) ENGINE=InnoDB
    DEFAULT CHARSET=utf8mb4
    COLLATE=utf8mb4_unicode_ci;


-- ============================================================
-- TABLE 2: PRICING_HISTORY
-- Stores historical option pricing calculations
-- ============================================================

CREATE TABLE IF NOT EXISTS pricing_history (

                                               id BIGINT NOT NULL AUTO_INCREMENT,

                                               symbol VARCHAR(30) NOT NULL,

    exchange_name VARCHAR(20),

    option_type VARCHAR(10) NOT NULL,

    stock_price DOUBLE NOT NULL,

    strike_price DOUBLE NOT NULL,

    volatility DOUBLE NOT NULL,

    risk_free_rate DOUBLE NOT NULL,

    maturity DOUBLE NOT NULL,

    option_price DOUBLE NOT NULL,

    execution_time_ns BIGINT,

    created_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),

    INDEX idx_pricing_symbol (
                                 symbol
                             ),

    INDEX idx_pricing_created_at (
                                     created_at
                                 )

    ) ENGINE=InnoDB
    DEFAULT CHARSET=utf8mb4
    COLLATE=utf8mb4_unicode_ci;


-- ============================================================
-- INITIAL STOCK DATA
-- ============================================================

INSERT INTO stocks (
    symbol,
    company_name,
    exchange_name,
    current_price,
    currency,
    active,
    created_at,
    updated_at
)
VALUES
    (
        'RELIANCE',
        'Reliance Industries',
        'NSE',
        0.0,
        'INR',
        TRUE,
        NOW(6),
        NOW(6)
    ),
    (
        'TCS',
        'Tata Consultancy Services',
        'NSE',
        0.0,
        'INR',
        TRUE,
        NOW(6),
        NOW(6)
    ),
    (
        'INFY',
        'Infosys',
        'NSE',
        0.0,
        'INR',
        TRUE,
        NOW(6),
        NOW(6)
    ),
    (
        'AAPL',
        'Apple Inc.',
        'NASDAQ',
        0.0,
        'USD',
        TRUE,
        NOW(6),
        NOW(6)
    ),
    (
        'MSFT',
        'Microsoft Corporation',
        'NASDAQ',
        0.0,
        'USD',
        TRUE,
        NOW(6),
        NOW(6)
    );


-- ============================================================
-- VERIFY DATABASE TABLES
-- ============================================================

SHOW TABLES;

DESCRIBE stocks;

DESCRIBE pricing_history;

-- ============================================================
-- END OF SCHEMA
-- ============================================================
