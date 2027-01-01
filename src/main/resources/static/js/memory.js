
"use strict";

const MEMORY_API = "/api/memory";

document.addEventListener("DOMContentLoaded", () => {
    initializeMemoryControls();
    refreshMemoryInfo();
});

function initializeMemoryControls() {
    document.getElementById("refresh-memory")
        ?.addEventListener("click", refreshMemoryInfo);

    document.getElementById("memory-write-form")
        ?.addEventListener("submit", async event => {
            event.preventDefault();
            await writeMemoryValue();
        });

    document.getElementById("memory-read-form")
        ?.addEventListener("submit", async event => {
            event.preventDefault();
            await readMemoryValue();
        });

    document.getElementById("memory-batch-form")
        ?.addEventListener("submit", async event => {
            event.preventDefault();
            await writeBatchMemory();
        });

    document.getElementById("clear-memory")
        ?.addEventListener("click", clearMemory);
}

async function refreshMemoryInfo() {
    try {
        const response = await fetch(`${MEMORY_API}/info`, {
            headers: { "Accept": "application/json" },
            cache: "no-store"
        });

        const data = await readMemoryResponse(response);

        const capacity = Number(data.capacity ?? 0);
        const stored = Number(data.storedSize ?? 0);
        const allocatedBytes = Number(data.allocatedBytes ?? 0);

        const utilization = Number(
            data.utilization ??
            data.memoryUtilization ??
            (capacity > 0 ? stored / capacity * 100 : 0)
        );

        setMemoryText("memory-capacity", formatNumber(capacity));
        setMemoryText("memory-stored", formatNumber(stored));
        setMemoryText("memory-bytes", formatBytes(allocatedBytes));
        setMemoryText(
            "memory-utilization",
            `${formatNumber(utilization, 2)}%`
        );

        setMemoryText(
            "memory-writes",
            formatNumber(data.totalWrites ?? 0)
        );

        setMemoryText(
            "memory-reads",
            formatNumber(data.totalReads ?? 0)
        );

        setMemoryText(
            "memory-available",
            formatNumber(Math.max(0, capacity - stored))
        );

        const progress = document.getElementById("memory-progress");

        if (progress) {
            const percentage = Math.min(
                100,
                Math.max(0, utilization)
            );

            progress.style.width = `${percentage}%`;
            progress.setAttribute("aria-valuenow", String(percentage));
        }

        setMemoryText(
            "memory-progress-label",
            `${formatNumber(utilization, 2)}% utilized`
        );

        document.dispatchEvent(
            new CustomEvent("panama:memory-updated", {
                detail: data
            })
        );

    } catch (error) {
        showMemoryMessage(error.message, "error");
    }
}

async function writeMemoryValue() {
    const index = Number(
        document.getElementById("write-index")?.value
    );

    const value = Number(
        document.getElementById("write-value")?.value
    );

    if (!Number.isInteger(index) || index < 0 || !Number.isFinite(value)) {
        showMemoryMessage(
            "Enter a valid non-negative index and numeric value.",
            "error"
        );
        return;
    }

    try {
        const response = await fetch(`${MEMORY_API}/write`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "Accept": "application/json"
            },
            body: JSON.stringify({ index, value })
        });

        await readMemoryResponse(response);

        showMemoryMessage(
            `Successfully wrote ${value} at index ${index}.`,
            "success"
        );

        await refreshMemoryInfo();

    } catch (error) {
        showMemoryMessage(error.message, "error");
    }
}

async function readMemoryValue() {
    const index = Number(
        document.getElementById("read-index")?.value
    );

    if (!Number.isInteger(index) || index < 0) {
        showMemoryMessage("Enter a valid non-negative index.", "error");
        return;
    }

    try {
        const response = await fetch(
            `${MEMORY_API}/read/${encodeURIComponent(index)}`,
            {
                headers: { "Accept": "application/json" },
                cache: "no-store"
            }
        );

        const data = await readMemoryResponse(response);

        // Supports common response shapes:
        // { value: 12.5 }, { data: 12.5 }, or a raw number.
        const value = typeof data === "number"
            ? data
            : data.value ?? data.data ?? data.result;

        if (value === undefined || !Number.isFinite(Number(value))) {
            throw new Error(
                "The memory read response does not contain a numeric value."
            );
        }

        setMemoryText("memory-read-value", String(value));

        const result = document.getElementById("memory-read-result");
        if (result) result.hidden = false;

        showMemoryMessage(
            `Successfully read index ${index}.`,
            "success"
        );

        await refreshMemoryInfo();

    } catch (error) {
        showMemoryMessage(error.message, "error");
    }
}

async function writeBatchMemory() {
    const input = document.getElementById("batch-values")?.value || "";

    const values = input
        .split(/[\s,;]+/)
        .map(value => value.trim())
        .filter(Boolean)
        .map(Number);

    if (values.length === 0 || values.some(value => !Number.isFinite(value))) {
        showMemoryMessage(
            "Enter one or more valid numbers separated by commas or spaces.",
            "error"
        );
        return;
    }

    try {
        const response = await fetch(`${MEMORY_API}/batch`, {
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "Accept": "application/json"
            },
            body: JSON.stringify(values)
        });

        await readMemoryResponse(response);

        showMemoryMessage(
            `Batch write completed for ${values.length} values.`,
            "success"
        );

        await refreshMemoryInfo();

    } catch (error) {
        showMemoryMessage(error.message, "error");
    }
}

async function clearMemory() {
    const confirmed = window.confirm(
        "Are you sure you want to clear the off-heap memory?"
    );

    if (!confirmed) return;

    try {
        const response = await fetch(`${MEMORY_API}/clear`, {
            method: "DELETE",
            headers: { "Accept": "application/json" }
        });

        await readMemoryResponse(response);

        showMemoryMessage(
            "Off-heap memory clear request completed.",
            "success"
        );

        await refreshMemoryInfo();

    } catch (error) {
        showMemoryMessage(error.message, "error");
    }
}

async function readMemoryResponse(response) {
    let data = null;
    const text = await response.text();

    if (text) {
        try {
            data = JSON.parse(text);
        } catch {
            data = text;
        }
    }

    if (!response.ok) {
        const message = typeof data === "object" && data !== null
            ? data.message || data.error
            : data;

        throw new Error(
            message || `Memory API request failed: HTTP ${response.status}`
        );
    }

    return data;
}

function showMemoryMessage(message, type = "success") {
    const element = document.getElementById("memory-message");
    if (!element) return;

    element.textContent = message;
    element.classList.remove("success", "error", "warning");
    element.classList.add(type);
    element.hidden = false;
}

function setMemoryText(id, value) {
    const element = document.getElementById(id);
    if (element) element.textContent = value;
}

function formatNumber(value, digits = 0) {
    const number = Number(value);

    if (!Number.isFinite(number)) return "—";

    return number.toLocaleString("en-IN", {
        minimumFractionDigits: digits,
        maximumFractionDigits: digits
    });
}

function formatBytes(bytes) {
    const number = Number(bytes);

    if (!Number.isFinite(number) || number < 0) return "—";
    if (number === 0) return "0 B";

    const units = ["B", "KB", "MB", "GB", "TB"];
    const index = Math.min(
        Math.floor(Math.log(number) / Math.log(1024)),
        units.length - 1
    );

    return `${(number / Math.pow(1024, index)).toFixed(2)} ${units[index]}`;
}

window.PanamaMemory = {
    refreshMemoryInfo,
    writeMemoryValue,
    readMemoryValue,
    writeBatchMemory,
    clearMemory
};

