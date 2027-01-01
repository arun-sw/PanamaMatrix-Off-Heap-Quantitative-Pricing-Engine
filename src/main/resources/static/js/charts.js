
"use strict";

document.addEventListener("DOMContentLoaded", () => {
    initializePanamaCharts();
});

const panamaCharts = {};

function initializePanamaCharts() {
    if (typeof Chart === "undefined") {
        console.warn("Chart.js is not loaded.");
        return;
    }

    createPricingChart();
    createHeapChart();
    createSystemChart();

    document.addEventListener("panama:pricing-complete", event => {
        addPricingPoint(event.detail);
    });

    document.addEventListener("panama:memory-updated", event => {
        updateHeapChart(event.detail);
    });

    document.addEventListener("panama:multi-pricing-complete", event => {
        const results = event.detail?.results || [];

        results.forEach(item => {
            const price = Number(item.optionPrice);

            if (Number.isFinite(price)) {
                addPricingPoint({
                    optionType: item.optionType || "OPTION",
                    price
                });
            }
        });
    });
}

function createPricingChart() {
    const canvas = document.getElementById("pricingChart");
    if (!canvas) return;

    panamaCharts.pricing = new Chart(canvas, {
        type: "line",
        data: {
            labels: [],
            datasets: [{
                label: "Calculated option price",
                data: [],
                borderWidth: 2,
                tension: 0.35,
                pointRadius: 3,
                fill: false
            }]
        },
        options: commonChartOptions({
            yTitle: "Option price",
            xTitle: "Calculation time"
        })
    });
}

function createHeapChart() {
    const canvas = document.getElementById("heapChart");
    if (!canvas) return;

    panamaCharts.heap = new Chart(canvas, {
        type: "doughnut",
        data: {
            labels: ["Stored", "Available"],
            datasets: [{
                data: [0, 100],
                borderWidth: 0,
                hoverOffset: 5
            }]
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            cutout: "72%",
            plugins: {
                legend: {
                    position: "bottom",
                    labels: { color: "#aebbd0" }
                }
            }
        }
    });
}

function createSystemChart() {
    const canvas = document.getElementById("systemChart");
    if (!canvas) return;

    panamaCharts.system = new Chart(canvas, {
        type: "line",
        data: {
            labels: [],
            datasets: [{
                label: "Frontend activity",
                data: [],
                borderWidth: 2,
                tension: 0.3,
                pointRadius: 2,
                fill: false
            }]
        },
        options: commonChartOptions({
            yTitle: "Events",
            xTitle: "Recent activity"
        })
    });

    // This counts frontend activity events only.
    let eventCount = 0;

    [
        "panama:pricing-complete",
        "panama:multi-pricing-complete",
        "panama:memory-updated"
    ].forEach(eventName => {
        document.addEventListener(eventName, () => {
            eventCount++;
            addSystemPoint(eventCount);
        });
    });
}

function commonChartOptions(labels = {}) {
    return {
        responsive: true,
        maintainAspectRatio: false,
        interaction: {
            intersect: false,
            mode: "index"
        },
        plugins: {
            legend: {
                labels: { color: "#aebbd0" }
            }
        },
        scales: {
            x: {
                title: {
                    display: Boolean(labels.xTitle),
                    text: labels.xTitle,
                    color: "#aebbd0"
                },
                ticks: { color: "#8795aa" },
                grid: { color: "rgba(255,255,255,0.05)" }
            },
            y: {
                beginAtZero: true,
                title: {
                    display: Boolean(labels.yTitle),
                    text: labels.yTitle,
                    color: "#aebbd0"
                },
                ticks: { color: "#8795aa" },
                grid: { color: "rgba(255,255,255,0.05)" }
            }
        }
    };
}

function addPricingPoint(result) {
    const chart = panamaCharts.pricing;
    if (!chart) return;

    const price = Number(result?.price);

    if (!Number.isFinite(price)) return;

    const time = new Date().toLocaleTimeString("en-IN", {
        hour: "2-digit",
        minute: "2-digit",
        second: "2-digit"
    });

    chart.data.labels.push(time);
    chart.data.datasets[0].data.push(price);

    keepRecentPoints(chart, 20);
    chart.update();
}

function updateHeapChart(data) {
    const chart = panamaCharts.heap;
    if (!chart) return;

    const capacity = Number(data.capacity ?? 0);
    const stored = Number(data.storedSize ?? 0);

    if (!Number.isFinite(capacity) || capacity <= 0 ||
        !Number.isFinite(stored)) {
        return;
    }

    const safeStored = Math.max(0, Math.min(stored, capacity));
    const available = Math.max(0, capacity - safeStored);

    chart.data.datasets[0].data = [safeStored, available];
    chart.update();
}

function addSystemPoint(count) {
    const chart = panamaCharts.system;
    if (!chart) return;

    const time = new Date().toLocaleTimeString("en-IN", {
        hour: "2-digit",
        minute: "2-digit",
        second: "2-digit"
    });

    chart.data.labels.push(time);
    chart.data.datasets[0].data.push(count);

    keepRecentPoints(chart, 20);
    chart.update();
}

function keepRecentPoints(chart, limit) {
    while (chart.data.labels.length > limit) {
        chart.data.labels.shift();

        chart.data.datasets.forEach(dataset => {
            dataset.data.shift();
        });
    }
}

window.PanamaCharts = {
    refresh: () => {
        Object.values(panamaCharts).forEach(chart => chart.update());
    }
};
