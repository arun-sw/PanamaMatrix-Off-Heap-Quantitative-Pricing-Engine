
"use strict";

document.addEventListener("DOMContentLoaded", () => {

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
        if (element) element.hidden = true;
    }

    function getNumber(id, label, allowZero = false) {

        const input = document.getElementById(id);
        const value = Number(input.value);

        if (
            input.value.trim() === "" ||
            !Number.isFinite(value) ||
            (allowZero ? value < 0 : value <= 0)
        ) {
            throw new Error(
                label + " must be a valid " +
                (allowZero ? "non-negative" : "positive") + " number."
            );
        }

        return value;
    }

    function getPricingRequest() {

        return {
            stockPrice: getNumber("stock-price", "Stock price"),
            strikePrice: getNumber("strike-price", "Strike price"),
            riskFreeRate: getNumber(
                "risk-free-rate",
                "Risk-free rate",
                true
            ),
            volatility: getNumber("volatility", "Volatility"),
            maturity: getNumber("maturity", "Maturity")
        };
    }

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

        const button = optionType === "CALL" ? callButton : putButton;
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

            if (!response.ok) {
                throw new Error(
                    data.message ||
                    data.error ||
                    "Pricing request failed with HTTP " + response.status
                );
            }

            displayPricingResult(data, optionType);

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

    function displayPricingResult(data, optionType) {

        const price = Number(data.price);

        if (!Number.isFinite(price)) {
            throw new Error("The pricing API returned an invalid price.");
        }

        document.getElementById("result-option-type").textContent =
            optionType + " OPTION";

        document.getElementById("result-price").textContent =
            price.toFixed(6);

        document.getElementById("result-status").textContent =
            data.status || "SUCCESS";

        const executionTime =
            data.executionTimeNs ??
            data.executionTime ??
            data.executionTimeNs;

        document.getElementById("result-execution-time").textContent =
            Number.isFinite(Number(executionTime))
                ? Number(executionTime).toLocaleString("en-IN") + " ns"
                : "Not provided";

        pricingResult.hidden = false;
    }

    if (pricingForm) {

        callButton.addEventListener("click", () => {
            calculateOption("CALL");
        });

        putButton.addEventListener("click", () => {
            calculateOption("PUT");
        });
    }

    // -------------------------------------------------------
    // MULTI-STOCK PRICING
    // -------------------------------------------------------

    const multiForm = document.getElementById("multi-stock-form");
    const multiError = document.getElementById("multi-error");
    const multiResults = document.getElementById("multi-results");
    const multiSummary = document.getElementById("multi-summary");

    function parseSymbols() {

        const raw = document.getElementById("multi-symbols").value;

        const symbols = raw
            .split(",")
            .map(symbol => symbol.trim().toUpperCase())
            .filter(Boolean);

        if (symbols.length === 0) {
            throw new Error("Enter at least one stock symbol.");
        }

        if (symbols.some(symbol =>
            !/^[A-Z0-9][A-Z0-9._-]{0,19}$/.test(symbol)
        )) {
            throw new Error("One or more stock symbols are invalid.");
        }

        return [...new Set(symbols)];
    }

    function getMultiStockRequest() {

        const exchange =
            document.getElementById("multi-exchange").value;

        const optionType =
            document.getElementById("multi-option-type").value;

        return {
            symbols: parseSymbols(),
            exchange: exchange,
            optionType: optionType,
            strikePrice: getNumber("multi-strike", "Strike price"),
            riskFreeRate: getNumber("multi-rate", "Risk-free rate", true),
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

    function createCell(value, className = "") {

        const cell = document.createElement("td");

        cell.textContent =
            value === null || value === undefined ? "—" : String(value);

        if (className) {
            cell.className = className;
        }

        return cell;
    }

    function renderMultiResults(data) {

        const results = Array.isArray(data.results)
            ? data.results
            : [];

        multiResults.replaceChildren();

        if (results.length === 0) {

            const row = document.createElement("tr");
            const cell = createCell("No pricing results returned.");

            cell.colSpan = 6;
            cell.className = "empty-state";

            row.appendChild(cell);
            multiResults.appendChild(row);

        } else {

            results.forEach(item => {

                const row = document.createElement("tr");

                row.appendChild(createCell(item.symbol));
                row.appendChild(createCell(item.exchange));
                row.appendChild(createCell(
                    formatPrice(item.stockPrice)
                ));
                row.appendChild(createCell(item.optionType));

                row.appendChild(createCell(
                    formatPrice(item.optionPrice)
                ));

                const status = String(item.status || "UNKNOWN");
                const statusClass =
                    status.toUpperCase() === "SUCCESS"
                        ? "status-success"
                        : "status-failed";

                row.appendChild(createCell(status, statusClass));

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

    function formatPrice(value) {

        if (value === null || value === undefined) {
            return "—";
        }

        const number = Number(value);

        return Number.isFinite(number)
            ? number.toFixed(4)
            : "—";
    }

    if (multiForm) {

        multiForm.addEventListener("submit", async event => {

            event.preventDefault();

            hideMessage(multiError);

            let requestBody;

            try {
                requestBody = getMultiStockRequest();
            } catch (error) {
                showMessage(multiError, error.message);
                return;
            }

            const button =
                document.getElementById("multi-calculate");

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

                if (!response.ok) {
                    throw new Error(
                        data.message ||
                        data.error ||
                        "Multi-stock request failed with HTTP " +
                        response.status
                    );
                }

                renderMultiResults(data);

            } catch (error) {

                showMessage(multiError, error.message);

                console.error("Multi-stock pricing error:", error);

            } finally {

                button.disabled = false;
                button.textContent = originalText;
            }
        });
    }

});
