
"use strict";

document.addEventListener("DOMContentLoaded", () => {

    // =======================================================
    // SINGLE STOCK PRICING
    // =======================================================

    const pricingForm = document.getElementById("pricing-form");
    const callButton = document.getElementById("calculate-call");
    const putButton = document.getElementById("calculate-put");

    const pricingError = document.getElementById("pricing-error");
    const pricingResult = document.getElementById("pricing-result");

    function showMessage(element, message, type = "error") {

        if (!element) return;

        element.textContent = message;

        element.className = "message " +
            (type === "success" ? "success-message" : "error-message");

        element.hidden = false;
    }

    function hideMessage(element) {

        if (element) {
            element.hidden = true;
        }
    }

    // =======================================================
    // NUMBER VALIDATION
    // =======================================================

    function getNumber(id, label, allowZero = false) {

        const input = document.getElementById(id);

        if (!input) {
            throw new Error("Missing input field: " + id);
        }

        const rawValue = input.value.trim();
        const value = Number(rawValue);

        if (
            rawValue === "" ||
            !Number.isFinite(value) ||
            (allowZero ? value < 0 : value <= 0)
        ) {
            throw new Error(
                label + " must be a valid " +
                (allowZero ? "non-negative" : "positive") +
                " number."
            );
        }

        return value;
    }

    // =======================================================
    // SINGLE STOCK REQUEST
    // =======================================================

    function getPricingRequest() {

        return {
            stockPrice: getNumber("stock-price", "Stock price"),

            strikePrice: getNumber("strike-price", "Strike price"),

            riskFreeRate: getNumber(
                "risk-free-rate",
                "Risk-free rate",
                true
            ),

            volatility: getNumber(
                "volatility",
                "Volatility"
            ),

            maturity: getNumber(
                "maturity",
                "Maturity"
            )
        };
    }

    // =======================================================
    // CALCULATE CALL / PUT
    // =======================================================

    async function calculateOption(optionType) {

        hideMessage(pricingError);

        if (pricingResult) {
            pricingResult.hidden = true;
        }

        let requestBody;

        try {
            requestBody = getPricingRequest();
        } catch (error) {

            showMessage(pricingError, error.message);

            return;
        }

        const button =
            optionType === "CALL" ? callButton : putButton;

        if (!button) {
            showMessage(pricingError, "Pricing button not found.");
            return;
        }

        const originalText = button.textContent;

        button.disabled = true;
        button.textContent = "Calculating...";

        try {

            const response = await fetch(
                "/api/pricing/" + optionType.toLowerCase(),
                {
                    method: "POST",

                    headers: {
                        "Content-Type": "application/json",
                        "Accept": "application/json"
                    },

                    body: JSON.stringify(requestBody)
                }
            );

            const data = await response.json().catch(() => ({}));

            console.log("Pricing API HTTP Status:", response.status);
            console.log("Pricing API Response:", data);

            if (!response.ok) {

                throw new Error(
                    data.message ||
                    data.error ||
                    "Pricing request failed with HTTP " +
                    response.status
                );
            }

            displayPricingResult(data, optionType);

            showMessage(
                pricingError,
                "Option price calculated successfully.",
                "success"
            );

        } catch (error) {

            showMessage(
                pricingError,
                error.message || "Unable to calculate option price."
            );

            console.error("Pricing API error:", error);

        } finally {

            button.disabled = false;
            button.textContent = originalText;
        }
    }

    // =======================================================
    // DISPLAY SINGLE STOCK RESULT
    // =======================================================

    function displayPricingResult(data, optionType) {

        // IMPORTANT:
        // PricingResponse.java uses optionPrice, not price.

        const rawPrice = data.optionPrice;

        if (
            rawPrice === null ||
            rawPrice === undefined ||
            rawPrice === ""
        ) {
            throw new Error(
                "The pricing API did not return an option price."
            );
        }

        const price = Number(rawPrice);

        if (!Number.isFinite(price) || price < 0) {

            throw new Error(
                "The pricing API returned an invalid option price."
            );
        }

        const optionTypeElement =
            document.getElementById("result-option-type");

        const priceElement =
            document.getElementById("result-price");

        const statusElement =
            document.getElementById("result-status");

        const executionElement =
            document.getElementById("result-execution-time");

        if (
            !optionTypeElement ||
            !priceElement ||
            !statusElement ||
            !executionElement ||
            !pricingResult
        ) {
            throw new Error("Pricing result HTML elements are missing.");
        }

        optionTypeElement.textContent =
            optionType + " OPTION";

        priceElement.textContent =
            price.toFixed(6);

        statusElement.textContent =
            data.status || "SUCCESS";

        const executionTime = data.executionTimeNs;

        executionElement.textContent =
            executionTime !== null &&
            executionTime !== undefined &&
            Number.isFinite(Number(executionTime)) &&
            Number(executionTime) >= 0
                ? Number(executionTime).toLocaleString("en-IN") + " ns"
                : "Not provided";

        pricingResult.hidden = false;
    }

    // =======================================================
    // SINGLE STOCK BUTTON EVENTS
    // =======================================================

    if (pricingForm && callButton && putButton) {

        pricingForm.addEventListener("submit", event => {
            event.preventDefault();
        });

        callButton.addEventListener("click", () => {
            calculateOption("CALL");
        });

        putButton.addEventListener("click", () => {
            calculateOption("PUT");
        });
    }

    // =======================================================
    // MULTI-STOCK PRICING
    // =======================================================

    const multiForm =
        document.getElementById("multi-stock-form");

    const multiError =
        document.getElementById("multi-error");

    const multiResults =
        document.getElementById("multi-results");

    const multiSummary =
        document.getElementById("multi-summary");

    // =======================================================
    // PARSE STOCK SYMBOLS
    // =======================================================

    function parseSymbols() {

        const input = document.getElementById("multi-symbols");

        if (!input) {
            throw new Error("Stock symbols input not found.");
        }

        const raw = input.value;

        const symbols = raw
            .split(",")
            .map(symbol => symbol.trim().toUpperCase())
            .filter(Boolean);

        if (symbols.length === 0) {
            throw new Error("Enter at least one stock symbol.");
        }

        if (
            symbols.some(symbol =>
                !/^[A-Z0-9][A-Z0-9._-]{0,19}$/.test(symbol)
            )
        ) {
            throw new Error("One or more stock symbols are invalid.");
        }

        return [...new Set(symbols)];
    }

    // =======================================================
    // MULTI-STOCK REQUEST
    // =======================================================

    function getMultiStockRequest() {

        const exchange =
            document.getElementById("multi-exchange").value;

        const optionType =
            document.getElementById("multi-option-type").value;

        return {

            symbols: parseSymbols(),

            exchange: exchange,

            optionType: optionType,

            strikePrice: getNumber(
                "multi-strike",
                "Strike price"
            ),

            riskFreeRate: getNumber(
                "multi-rate",
                "Risk-free rate",
                true
            ),

            volatility: getNumber(
                "multi-volatility",
                "Volatility"
            ),

            maturity: getNumber(
                "multi-maturity",
                "Maturity"
            )
        };
    }

    // =======================================================
    // CREATE TABLE CELL
    // =======================================================

    function createCell(value, className = "") {

        const cell = document.createElement("td");

        cell.textContent =
            value === null || value === undefined
                ? "—"
                : String(value);

        if (className) {
            cell.className = className;
        }

        return cell;
    }

    // =======================================================
    // FORMAT PRICE
    // =======================================================

    function formatPrice(value) {

        if (value === null || value === undefined || value === "") {
            return "—";
        }

        const number = Number(value);

        return Number.isFinite(number)
            ? number.toFixed(4)
            : "—";
    }

    // =======================================================
    // RENDER MULTI-STOCK RESULTS
    // =======================================================

    function renderMultiResults(data) {

        if (!multiResults || !multiSummary) {
            throw new Error("Multi-stock result HTML elements are missing.");
        }

        const results = Array.isArray(data.results)
            ? data.results
            : [];

        multiResults.replaceChildren();

        if (results.length === 0) {

            const row = document.createElement("tr");

            const cell = createCell(
                "No pricing results returned."
            );

            cell.colSpan = 6;
            cell.className = "empty-state";

            row.appendChild(cell);

            multiResults.appendChild(row);

        } else {

            results.forEach(item => {

                const row = document.createElement("tr");

                row.appendChild(createCell(item.symbol));

                row.appendChild(createCell(item.exchange));

                row.appendChild(
                    createCell(formatPrice(item.stockPrice))
                );

                row.appendChild(createCell(item.optionType));

                row.appendChild(
                    createCell(formatPrice(item.optionPrice))
                );

                const status = String(
                    item.status || "UNKNOWN"
                );

                const statusClass =
                    status.toUpperCase() === "SUCCESS"
                        ? "status-success"
                        : "status-failed";

                row.appendChild(
                    createCell(status, statusClass)
                );

                multiResults.appendChild(row);
            });
        }

        multiSummary.replaceChildren();

        addSummary("Total stocks", data.totalStocks);
        addSummary("Successful", data.successfulStocks);
        addSummary("Failed", data.failedStocks);

        multiSummary.hidden = false;

        function addSummary(label, value) {

            const item = document.createElement("div");

            item.className = "summary-item";

            const small = document.createElement("small");

            small.textContent = label;

            const strong = document.createElement("strong");

            strong.textContent =
                value === null || value === undefined
                    ? "—"
                    : String(value);

            item.append(small, strong);

            multiSummary.appendChild(item);
        }
    }

    // =======================================================
    // MULTI-STOCK FORM SUBMISSION
    // =======================================================

    if (multiForm) {

        multiForm.addEventListener("submit", async event => {

            event.preventDefault();

            hideMessage(multiError);

            if (multiSummary) {
                multiSummary.hidden = true;
            }

            let requestBody;

            try {

                requestBody = getMultiStockRequest();

            } catch (error) {

                showMessage(multiError, error.message);

                return;
            }

            const button =
                document.getElementById("multi-calculate");

            if (!button) {
                showMessage(
                    multiError,
                    "Multi-stock calculate button not found."
                );
                return;
            }

            const originalText = button.textContent;

            button.disabled = true;
            button.textContent = "Processing...";

            try {

                const response = await fetch(
                    "/api/pricing/multiple",
                    {
                        method: "POST",

                        headers: {
                            "Content-Type": "application/json",
                            "Accept": "application/json"
                        },

                        body: JSON.stringify(requestBody)
                    }
                );

                const data = await response.json().catch(() => ({}));

                console.log(
                    "Multi-stock API HTTP Status:",
                    response.status
                );

                console.log(
                    "Multi-stock API Response:",
                    data
                );

                if (!response.ok) {

                    throw new Error(
                        data.message ||
                        data.error ||
                        "Multi-stock request failed with HTTP " +
                        response.status
                    );
                }

                renderMultiResults(data);

                showMessage(
                    multiError,
                    "Multi-stock pricing request completed.",
                    "success"
                );

            } catch (error) {

                showMessage(multiError, error.message);

                console.error(
                    "Multi-stock pricing error:",
                    error
                );

            } finally {

                button.disabled = false;
                button.textContent = originalText;
            }
        });
    }

});
