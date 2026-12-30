
"use strict";

document.addEventListener("DOMContentLoaded", () => {

    const API = "/api/memory";

    const messageElement =
        document.getElementById("memory-message");

    function showMessage(message, type = "success") {

        if (!messageElement) return;

        messageElement.textContent = message;

        messageElement.className =
            "message " +
            (type === "success"
                ? "success-message"
                : "error-message");

        messageElement.hidden = false;
    }

    function hideMessage() {
        if (messageElement) {
            messageElement.hidden = true;
        }
    }

    async function apiRequest(url, options = {}) {

        const response = await fetch(url, {
            ...options,
            headers: {
                "Accept": "application/json",
                ...(options.body
                    ? { "Content-Type": "application/json" }
                    : {}),
                ...options.headers
            }
        });

        const text = await response.text();

        let data = {};

        if (text) {
            try {
                data = JSON.parse(text);
            } catch {
                data = { message: text };
            }
        }

        if (!response.ok) {
            throw new Error(
                data.message ||
                data.error ||
                "Request failed with HTTP " + response.status
            );
        }

        return data;
    }

    function getInteger(id, label) {

        const input = document.getElementById(id);
        const value = Number(input.value);

        if (
            input.value.trim() === "" ||
            !Number.isSafeInteger(value) ||
            value < 0
        ) {
            throw new Error(
                label + " must be a non-negative integer."
            );
        }

        return value;
    }

    function getFiniteNumber(id, label) {

        const input = document.getElementById(id);
        const value = Number(input.value);

        if (
            input.value.trim() === "" ||
            !Number.isFinite(value)
        ) {
            throw new Error(
                label + " must be a valid finite number."
            );
        }

        return value;
    }

    function displayNumber(value) {

        if (value === null || value === undefined) {
            return "—";
        }

        const number = Number(value);

        return Number.isFinite(number)
            ? number.toLocaleString("en-IN")
            : "—";
    }

    // -------------------------------------------------------
    // REFRESH MEMORY INFORMATION
    // -------------------------------------------------------

    async function refreshMemoryInfo() {

        try {

            const data = await apiRequest(API + "/info");

            updateMemoryDashboard(data);

            const connection =
                document.getElementById("memory-connection");

            if (connection) {
                connection.textContent = "Connected";
            }

        } catch (error) {

            const connection =
                document.getElementById("memory-connection");

            if (connection) {
                connection.textContent = "Unavailable";
            }

            console.error("Memory information error:", error);
            showMessage(error.message, "error");
        }
    }

    function updateMemoryDashboard(data) {

        const capacity = Number(data.capacity);
        const storedSize = Number(data.storedSize);

        const utilization = Number(
            data.utilization ??
            data.memoryUtilization ??
            (
                Number.isFinite(capacity) && capacity > 0
                    ? storedSize / capacity * 100
                    : 0
            )
        );

        document.getElementById("memory-capacity").textContent =
            displayNumber(data.capacity);

        document.getElementById("memory-stored").textContent =
            displayNumber(data.storedSize);

        document.getElementById("memory-bytes").textContent =
            formatBytes(data.allocatedBytes);

        document.getElementById("memory-utilization").textContent =
            Number.isFinite(utilization)
                ? utilization.toFixed(2) + "%"
                : "—";

        document.getElementById("memory-writes").textContent =
            displayNumber(data.totalWrites);

        document.getElementById("memory-reads").textContent =
            displayNumber(data.totalReads);

        const available =
            Number.isFinite(capacity) && Number.isFinite(storedSize)
                ? Math.max(0, capacity - storedSize)
                : null;

        document.getElementById("memory-available").textContent =
            displayNumber(available);

        const safeUtilization = Number.isFinite(utilization)
            ? Math.max(0, Math.min(100, utilization))
            : 0;

        document.getElementById("memory-progress").style.width =
            safeUtilization + "%";

        document.getElementById("memory-progress-label").textContent =
            safeUtilization.toFixed(2) + "%";
    }

    function formatBytes(bytes) {

        if (bytes === null || bytes === undefined) {
            return "—";
        }

        const value = Number(bytes);

        if (!Number.isFinite(value)) {
            return "—";
        }

        if (value < 1024) {
            return value + " B";
        }

        if (value < 1024 * 1024) {
            return (value / 1024).toFixed(2) + " KB";
        }

        return (value / (1024 * 1024)).toFixed(2) + " MB";
    }

    // -------------------------------------------------------
    // WRITE SINGLE VALUE
    // -------------------------------------------------------

    const writeForm =
        document.getElementById("memory-write-form");

    writeForm.addEventListener("submit", async event => {

        event.preventDefault();
        hideMessage();

        let index;
        let value;

        try {

            index = getInteger("write-index", "Memory index");
            value = getFiniteNumber("write-value", "Value");

        } catch (error) {

            showMessage(error.message, "error");
            return;
        }

        const button = document.getElementById("write-button");

        button.disabled = true;
        button.textContent = "Writing...";

        try {

            const data = await apiRequest(API + "/write", {
                method: "POST",
                body: JSON.stringify({
                    index: index,
                    value: value
                })
            });

            showMessage(
                data.message ||
                "Value successfully written at index " + index
            );

            await refreshMemoryInfo();

        } catch (error) {

            showMessage(error.message, "error");

        } finally {

            button.disabled = false;
            button.textContent = "Write Value";
        }
    });

    // -------------------------------------------------------
    // READ SINGLE VALUE
    // -------------------------------------------------------

    const readForm =
        document.getElementById("memory-read-form");

    readForm.addEventListener("submit", async event => {

        event.preventDefault();
        hideMessage();

        let index;

        try {
            index = getInteger("read-index", "Memory index");
        } catch (error) {
            showMessage(error.message, "error");
            return;
        }

        const button = document.getElementById("read-button");

        button.disabled = true;
        button.textContent = "Reading...";

        try {

            const data = await apiRequest(
                API + "/read/" + encodeURIComponent(index)
            );

            const value = data.value;

            if (value === undefined || value === null) {
                throw new Error(
                    "The memory API did not return a value."
                );
            }

            document.getElementById("memory-read-value").textContent =
                displayNumber(value);

            document.getElementById("memory-read-result").hidden =
                false;

            showMessage(
                data.message ||
                "Successfully read value from index " + index
            );

            await refreshMemoryInfo();

        } catch (error) {

            showMessage(error.message, "error");

        } finally {

            button.disabled = false;
            button.textContent = "Read Value";
        }
    });

    // -------------------------------------------------------
    // BATCH WRITE
    // -------------------------------------------------------

    const batchForm =
        document.getElementById("memory-batch-form");

    batchForm.addEventListener("submit", async event => {

        event.preventDefault();
        hideMessage();

        const raw =
            document.getElementById("batch-values").value;

        let values;

        try {

            values = raw
                .split(",")
                .map(item => item.trim())
                .map(item => {

                    if (item === "") {
                        throw new Error(
                            "Remove empty entries from the batch values."
                        );
                    }

                    const number = Number(item);

                    if (!Number.isFinite(number)) {
                        throw new Error(
                            "Every batch value must be a finite number."
                        );
                    }

                    return number;
                });

            if (values.length === 0) {
                throw new Error("Enter at least one value.");
            }

        } catch (error) {

            showMessage(error.message, "error");
            return;
        }

        const button = document.getElementById("batch-button");

        button.disabled = true;
        button.textContent = "Storing...";

        try {

            const data = await apiRequest(API + "/batch", {
                method: "POST",
                body: JSON.stringify(values)
            });

            showMessage(
                data.message ||
                values.length + " values stored successfully."
            );

            await refreshMemoryInfo();

        } catch (error) {

            showMessage(error.message, "error");

        } finally {

            button.disabled = false;
            button.textContent = "Store Batch Values";
        }
    });

    // -------------------------------------------------------
    // REFRESH BUTTON
    // -------------------------------------------------------

    document.getElementById("refresh-memory")
        .addEventListener("click", async () => {

            hideMessage();
            await refreshMemoryInfo();

            if (messageElement.hidden) {
                showMessage("Memory statistics refreshed.");
            }
        });

    // -------------------------------------------------------
    // CLEAR MEMORY
    // -------------------------------------------------------

    document.getElementById("clear-memory")
        .addEventListener("click", async () => {

            const confirmed = window.confirm(
                "Are you sure you want to clear all off-heap memory values?"
            );

            if (!confirmed) return;

            hideMessage();

            const button =
                document.getElementById("clear-memory");

            button.disabled = true;
            button.textContent = "Clearing...";

            try {

                const data = await apiRequest(API + "/clear", {
                    method: "DELETE"
                });

                document.getElementById("memory-read-result").hidden =
                    true;

                showMessage(
                    data.message ||
                    "Off-heap memory cleared successfully."
                );

                await refreshMemoryInfo();

            } catch (error) {

                showMessage(error.message, "error");

            } finally {

                button.disabled = false;
                button.textContent = "Clear Memory";
            }
        });

    // Initial statistics and periodic refresh.
    refreshMemoryInfo();

    setInterval(refreshMemoryInfo, 15000);

});
