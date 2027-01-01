
"use strict";

/* =========================================================
   PANAMAMATRIX - PRICING MODULE
   Supported Exchanges: NSE, BSE, NASDAQ
========================================================= */

const PRICING_API = "/api/pricing";

/* =========================================================
   EXCHANGE CONFIGURATION
========================================================= */

const SUPPORTED_EXCHANGES = ["NSE", "BSE", "NASDAQ"];

const EXCHANGE_SYMBOLS = {
    NASDAQ: [
        "AAPL", "MSFT", "NVDA", "GOOGL", "GOOG",
        "AMZN", "META", "TSLA", "AVGO", "NFLX",
        "AMD", "INTC", "ADBE", "CSCO", "PEP",
        "QCOM", "TXN", "AMAT", "INTU", "COST"
    ],

    NSE: [
        "RELIANCE", "TCS", "INFY", "HDFCBANK",
        "ICICIBANK", "SBIN", "ITC", "LT",
        "AXISBANK", "KOTAKBANK", "BHARTIARTL",
        "TATAMOTORS", "TATASTEEL", "WIPRO",
        "HINDUNILVR", "MARUTI", "BAJFINANCE",
        "SUNPHARMA", "ONGC", "NTPC"
    ],

    BSE: [
        "RELIANCE", "TCS", "INFY", "HDFCBANK",
        "ICICIBANK", "SBIN", "ITC", "LT",
        "AXISBANK", "KOTAKBANK", "BHARTIARTL",
        "TATAMOTORS", "TATASTEEL", "WIPRO",
        "HINDUNILVR", "MARUTI", "BAJFINANCE",
        "SUNPHARMA", "ONGC", "NTPC"
    ]
};

/* =========================================================
   INITIALIZATION
========================================================= */

document.addEventListener("DOMContentLoaded", () => {
    initializeSinglePricing();
    initializeMultiStockPricing();
});

/* =========================================================
   COMMON HELPERS
========================================================= */

function getNumber(id) {
    const element = document.getElementById(id);

    if (!element || element.value.trim() === "") {
        return NaN;
    }

    return Number(element.value);
}

function getValue(id, defaultValue = "") {
    return document.getElementById(id)?.value ?? defaultValue;
}

function setText(id, value) {
    const element = document.getElementById(id);

    if (element) {
        element.textContent = value;
    }
}

function showMessage(elementId, message, type = "error") {
    const element = document.getElementById(elementId);

    if (!element) {
        console.error(message);
        return;
    }

    element.textContent = message;

    element.classList.remove(
        "error",
        "success",
        "warning"
    );

    element.classList.add(type);
    element.hidden = false;
}

function hideMessage(elementId) {
    const element = document.getElementById(elementId);

    if (element) {
        element.textContent = "";
        element.hidden = true;
    }
}

function setButtonLoading(button, loading) {
    if (!button) return;

    if (loading) {
        if (!button.dataset.originalText) {
            button.dataset.originalText = button.textContent;
        }

        button.disabled = true;
        button.textContent = "Processing...";
    } else {
        button.disabled = false;

        if (button.dataset.originalText) {
            button.textContent = button.dataset.originalText;
            delete button.dataset.originalText;
        }
    }
}

function formatCurrency(value) {
    return new Intl.NumberFormat("en-IN", {
        style: "currency",
        currency: "INR",
        minimumFractionDigits: 2,
        maximumFractionDigits: 4
    }).format(value);
}

function formatOptionalCurrency(value) {
    if (value === null || value === undefined || value === "") {
        return "—";
    }

    const number = Number(value);

    return Number.isFinite(number)
        ? formatCurrency(number)
        : "—";
}

function formatExecutionTime(value) {
    const executionTime = Number(value);

    if (!Number.isFinite(executionTime)) {
        return "Not provided";
    }

    return `${executionTime.toLocaleString("en-IN")} ns`;
}

async function readApiResponse(response) {
    let data;

    try {
        data = await response.json();
    } catch {
        throw new Error(
            `Invalid server response. HTTP ${response.status}`
        );
    }

    if (!response.ok) {
        throw new Error(
            data.message ||
            data.error ||
            data.detail ||
            `Request failed with HTTP ${response.status}`
        );
    }

    return data;
}

/* =========================================================
   INPUT VALIDATION
========================================================= */

function validatePricingInput(values) {
    if (
        Object.values(values).some(
            value => !Number.isFinite(value)
        )
    ) {
        return "Please enter valid numeric values in all fields.";
    }

    if (values.stockPrice <= 0) {
        return "Stock price must be greater than zero.";
    }

    if (values.strikePrice <= 0) {
        return "Strike price must be greater than zero.";
    }

    if (values.riskFreeRate < 0) {
        return "Risk-free rate cannot be negative.";
    }

    if (values.volatility <= 0) {
        return "Volatility must be greater than zero.";
    }

    if (values.maturity <= 0) {
        return "Maturity must be greater than zero.";
    }

    return null;
}

/* =========================================================
   SINGLE STOCK PRICING
========================================================= */

function initializeSinglePricing() {
    const form = document.getElementById("pricing-form");

    const callButton = document.getElementById("calculate-call");

    const putButton = document.getElementById("calculate-put");

    if (!form) return;

    form.addEventListener("submit", async event => {
        event.preventDefault();

        const optionType =
            event.submitter?.id === "calculate-put"
                ? "PUT"
                : "CALL";

        await calculateSingleOption(optionType);
    });

    callButton?.addEventListener("click", async event => {
        if (callButton.type !== "submit") {
            event.preventDefault();
            await calculateSingleOption("CALL");
        }
    });

    putButton?.addEventListener("click", async event => {
        if (putButton.type !== "submit") {
            event.preventDefault();
            await calculateSingleOption("PUT");
        }
    });
}

async function calculateSingleOption(optionType) {
    hideMessage("pricing-error");

    const values = {
        stockPrice: getNumber("stock-price"),
        strikePrice: getNumber("strike-price"),
        riskFreeRate: getNumber("risk-free-rate"),
        volatility: getNumber("volatility"),
        maturity: getNumber("maturity")
    };

    const validationError = validatePricingInput(values);

    if (validationError) {
        showMessage("pricing-error", validationError);
        return;
    }

    const button = document.getElementById(
        optionType === "CALL"
            ? "calculate-call"
            : "calculate-put"
    );

    setButtonLoading(button, true);

    try {
        const response = await fetch(
            `${PRICING_API}/${optionType.toLowerCase()}`,
            {
                method: "POST",
                headers: {
                    "Content-Type": "application/json",
                    "Accept": "application/json"
                },
                body: JSON.stringify(values)
            }
        );

        const data = await readApiResponse(response);

        // PricingResponse.java:
        // status, optionType, optionPrice, executionTimeNs

        const price = Number(
            data.optionPrice ?? data.price
        );

        if (!Number.isFinite(price)) {
            throw new Error(
                "The pricing API returned an invalid option price."
            );
        }

        const result = {
            optionType: data.optionType || optionType,
            price,
            status: data.status || "SUCCESS",
            executionTimeNs: data.executionTimeNs
        };

        displayPricingResult(result);

        document.dispatchEvent(
            new CustomEvent("panama:pricing-complete", {
                detail: {
                    optionType,
                    price,
                    input: values,
                    response: data
                }
            })
        );

    } catch (error) {
        console.error("Single pricing error:", error);
        showMessage("pricing-error", error.message);

    } finally {
        setButtonLoading(button, false);
    }
}

/* =========================================================
   SINGLE STOCK RESULT DISPLAY
========================================================= */

function displayPricingResult(result) {
    setText("result-option-type", result.optionType);
    setText("result-price", formatCurrency(result.price));
    setText("result-status", result.status);

    setText(
        "result-execution-time",
        formatExecutionTime(result.executionTimeNs)
    );

    const resultContainer =
        document.getElementById("pricing-result");

    if (resultContainer) {
        resultContainer.hidden = false;
        resultContainer.classList.add("visible");
    }
}

/* =========================================================
   EXCHANGE VALIDATION
========================================================= */

function validateSymbolsForExchange(symbols, exchange) {
    const selectedExchange = String(exchange).toUpperCase();

    if (!SUPPORTED_EXCHANGES.includes(selectedExchange)) {
        return "Unsupported exchange. Select NSE, BSE or NASDAQ.";
    }

    const invalidSymbols = symbols.filter(symbol => {
        const matchingExchange = Object.entries(EXCHANGE_SYMBOLS)
            .find(([, list]) => list.includes(symbol));

        return matchingExchange &&
            matchingExchange[0] !== selectedExchange;
    });

    if (invalidSymbols.length > 0) {
        return (
            `${invalidSymbols.join(", ")} do not match ` +
            `${selectedExchange}. Please select the correct exchange.`
        );
    }

    return null;
}

/* =========================================================
   MULTI-STOCK INITIALIZATION
========================================================= */

function initializeMultiStockPricing() {
    const form = document.getElementById("multi-stock-form");

    const button = document.getElementById("multi-calculate");

    if (!form) return;

    form.addEventListener("submit", async event => {
        event.preventDefault();
        await calculateMultipleStocks();
    });

    button?.addEventListener("click", async event => {
        if (button.type !== "submit") {
            event.preventDefault();
            await calculateMultipleStocks();
        }
    });
}

/* =========================================================
   MULTI-STOCK PRICING
========================================================= */

async function calculateMultipleStocks() {
    hideMessage("multi-error");

    const symbolsText = getValue("multi-symbols");

    const symbols = [
        ...new Set(
            symbolsText
                .split(/[\s,;]+/)
                .map(symbol => symbol.trim().toUpperCase())
                .filter(Boolean)
        )
    ];

    if (symbols.length === 0) {
        showMessage(
            "multi-error",
            "Please enter at least one stock symbol."
        );
        return;
    }

    const request = {
        symbols,

        exchange: getValue(
            "multi-exchange",
            "NASDAQ"
        ).toUpperCase(),

        optionType: getValue(
            "multi-option-type",
            "CALL"
        ).toUpperCase(),

        strikePrice: getNumber("multi-strike"),

        riskFreeRate: getNumber("multi-rate"),

        volatility: getNumber("multi-volatility"),

        maturity: getNumber("multi-maturity")
    };

    // Validate exchange.
    const symbolError = validateSymbolsForExchange(
        symbols,
        request.exchange
    );

    if (symbolError) {
        showMessage("multi-error", symbolError);
        return;
    }

    // Validate option type.
    if (!["CALL", "PUT"].includes(request.optionType)) {
        showMessage(
            "multi-error",
            "Option type must be CALL or PUT."
        );
        return;
    }

    // Validate numeric values.
    const validationError = validatePricingInput({
        stockPrice: 1,
        strikePrice: request.strikePrice,
        riskFreeRate: request.riskFreeRate,
        volatility: request.volatility,
        maturity: request.maturity
    });

    if (validationError) {
        showMessage("multi-error", validationError);
        return;
    }

    const button = document.getElementById("multi-calculate");

    setButtonLoading(button, true);

    try {
        const response = await fetch(
            `${PRICING_API}/multiple`,
            {
                method: "POST",
                headers: {
                    "Content-Type": "application/json",
                    "Accept": "application/json"
                },
                body: JSON.stringify(request)
            }
        );

        const data = await readApiResponse(response);

        if (!Array.isArray(data.results)) {
            throw new Error(
                "Invalid multi-stock response: results array is missing."
            );
        }

        displayMultiStockResults(data);

        document.dispatchEvent(
            new CustomEvent("panama:multi-pricing-complete", {
                detail: data
            })
        );

    } catch (error) {
        console.error("Multi-stock pricing error:", error);
        showMessage("multi-error", error.message);

    } finally {
        setButtonLoading(button, false);
    }
}

/* =========================================================
   MULTI-STOCK RESULT DISPLAY
========================================================= */

function displayMultiStockResults(data) {
    const container =
        document.getElementById("multi-results");

    const summary =
        document.getElementById("multi-summary");

    const total = Number(
        data.totalStocks ?? data.results.length
    );

    const successful = Number(
        data.successfulStocks ??
        data.results.filter(
            item => String(item.status).toUpperCase() === "SUCCESS"
        ).length
    );

    const failed = Number(
        data.failedStocks ?? Math.max(0, total - successful)
    );

    if (summary) {
        summary.textContent =
            `Total: ${total} | ` +
            `Successful: ${successful} | ` +
            `Failed: ${failed}`;
    }

    if (!container) return;

    const target = container.tagName === "TBODY"
        ? container
        : container.querySelector("tbody") || container;

    const rows = data.results.map(item => {
        const row = document.createElement("tr");

        const values = [
            item.symbol ?? "—",
            item.exchange ?? "—",
            formatOptionalCurrency(item.stockPrice),
            item.optionType ?? "—",
            formatOptionalCurrency(item.optionPrice),
            item.status ?? "UNKNOWN"
        ];

        values.forEach((value, index) => {
            const cell = document.createElement("td");

            cell.textContent = String(value);

            if (index === 5) {
                const successfulStatus =
                    String(value).toUpperCase() === "SUCCESS";

                cell.classList.add(
                    successfulStatus ? "success" : "error"
                );
            }

            row.appendChild(cell);
        });

        return row;
    });

    target.replaceChildren(...rows);
    container.hidden = false;
}

/* =========================================================
   CSV EXPORT
========================================================= */

function exportMultiStockResults() {
    const container =
        document.getElementById("multi-results");

    if (!container) {
        showMessage("multi-error", "Results table was not found.");
        return;
    }

    const table = container.closest("table") ||
        container.querySelector("table");

    if (!table) {
        showMessage("multi-error", "No pricing results are available.");
        return;
    }

    const rows = Array.from(table.querySelectorAll("tr"));

    if (rows.length <= 1) {
        showMessage("multi-error", "There are no pricing results to export.");
        return;
    }

    const csv = rows.map(row =>
        Array.from(row.querySelectorAll("th, td"))
            .map(cell =>
                `"${cell.textContent.replace(/"/g, '""')}"`
            )
            .join(",")
    ).join("\n");

    const blob = new Blob(
        [csv],
        { type: "text/csv;charset=utf-8;" }
    );

    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");

    link.href = url;
    link.download = "panamamatrix-pricing-results.csv";

    document.body.appendChild(link);
    link.click();
    link.remove();

    URL.revokeObjectURL(url);
}

/* =========================================================
   GLOBAL API
========================================================= */

window.PanamaPricing = {
    calculateSingleOption,
    calculateMultipleStocks,
    displayPricingResult,
    displayMultiStockResults,
    validateSymbolsForExchange,
    exportMultiStockResults
};
