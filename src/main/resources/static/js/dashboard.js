
"use strict";

document.addEventListener("DOMContentLoaded", () => {

    const clock = document.getElementById("current-time");

    function updateClock() {
        if (!clock) return;

        clock.textContent = new Intl.DateTimeFormat("en-IN", {
            timeZone: "Asia/Kolkata",
            hour: "2-digit",
            minute: "2-digit",
            second: "2-digit",
            hour12: false
        }).format(new Date());
    }

    updateClock();
    setInterval(updateClock, 1000);

    async function checkBackend() {

        const statusElement =
            document.getElementById("backend-status");

        const cardElement =
            document.getElementById("backend-card-status");

        if (!statusElement && !cardElement) return;

        try {
            const response = await fetch("/api/memory/info", {
                method: "GET",
                headers: {
                    "Accept": "application/json"
                }
            });

            if (!response.ok) {
                throw new Error("Backend returned HTTP " + response.status);
            }

            if (statusElement) {
                statusElement.textContent = "Connected";
            }

            if (cardElement) {
                cardElement.textContent = "Online";
            }

        } catch (error) {

            if (statusElement) {
                statusElement.textContent = "Unavailable";
            }

            if (cardElement) {
                cardElement.textContent = "Offline";
            }

            console.error("Backend connection check failed:", error);
        }
    }

    checkBackend();

    // Refresh the backend status periodically.
    setInterval(checkBackend, 30000);

});
