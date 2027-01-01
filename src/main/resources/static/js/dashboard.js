
"use strict";

document.addEventListener("DOMContentLoaded", () => {
    initializeNavigation();
    initializeClock();
    checkBackendStatus();

    // Refresh backend status periodically.
    window.setInterval(checkBackendStatus, 15000);
});

function initializeNavigation() {
    const navLinks = document.querySelectorAll(
        ".nav-link, [data-page-link]"
    );

    const sections = document.querySelectorAll(
        "[data-page-section], .page-section"
    );

    function activatePage(pageName) {
        if (!pageName) return;

        navLinks.forEach(link => {
            const target = link.dataset.page || link.dataset.pageLink ||
                link.getAttribute("href")?.replace("#", "");

            link.classList.toggle("active", target === pageName);
        });

        sections.forEach(section => {
            const sectionName = section.dataset.pageSection ||
                section.id;

            const active = sectionName === pageName;
            section.classList.toggle("active", active);

            if (section.hasAttribute("data-page-section")) {
                section.hidden = !active;
            }
        });

        window.location.hash = pageName;
    }

    navLinks.forEach(link => {
        link.addEventListener("click", event => {
            const target = link.dataset.page || link.dataset.pageLink ||
                link.getAttribute("href")?.replace("#", "");

            if (!target || target.startsWith("http")) return;

            const matchingSection = document.getElementById(target) ||
                document.querySelector(
                    `[data-page-section="${target}"]`
                );

            if (matchingSection) {
                event.preventDefault();
                activatePage(target);
            }
        });
    });

    const initialPage = window.location.hash.replace("#", "") ||
        document.querySelector(".nav-link.active")?.dataset.page ||
        "dashboard";

    activatePage(initialPage);
}

function initializeClock() {
    const timeElement = document.getElementById("current-time");
    const dateElement = document.getElementById("dashboard-date");

    function updateClock() {
        const now = new Date();

        if (timeElement) {
            timeElement.textContent = now.toLocaleTimeString("en-IN", {
                hour: "2-digit",
                minute: "2-digit",
                second: "2-digit",
                hour12: true
            });
        }

        if (dateElement) {
            dateElement.textContent = now.toLocaleDateString("en-IN", {
                weekday: "long",
                day: "2-digit",
                month: "long",
                year: "numeric"
            });
        }
    }

    updateClock();
    window.setInterval(updateClock, 1000);
}

async function checkBackendStatus() {
    const statusElements = [
        document.getElementById("backend-status"),
        document.getElementById("backend-card-status"),
        document.getElementById("dashboard-backend"),
        document.getElementById("api-backend-status")
    ].filter(Boolean);

    const dot = document.getElementById("sidebar-status-dot");

    try {
        const response = await fetch("/api/memory/info", {
            method: "GET",
            headers: { "Accept": "application/json" },
            cache: "no-store"
        });

        if (!response.ok) {
            throw new Error(`HTTP ${response.status}`);
        }

        // Verify that the endpoint returned JSON.
        await response.json();

        statusElements.forEach(element => {
            element.textContent = "Connected";
            element.classList.remove("offline", "error");
            element.classList.add("online");
        });

        if (dot) {
            dot.classList.remove("offline", "error");
            dot.classList.add("online");
        }

        document.dispatchEvent(
            new CustomEvent("panama:backend-status", {
                detail: { connected: true }
            })
        );

    } catch (error) {
        statusElements.forEach(element => {
            element.textContent = "Disconnected";
            element.classList.remove("online");
            element.classList.add("offline");
        });

        if (dot) {
            dot.classList.remove("online");
            dot.classList.add("offline");
        }

        document.dispatchEvent(
            new CustomEvent("panama:backend-status", {
                detail: {
                    connected: false,
                    error: error.message
                }
            })
        );
    }
}

window.PanamaDashboard = {
    checkBackendStatus,
    initializeNavigation
};
