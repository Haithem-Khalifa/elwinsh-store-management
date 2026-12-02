/**
 * Dashboard Analytics Charts Renderer (`dashboard/index.html`)
 *
 * Fetches aggregated JSON from `GET /dashboard/api/charts?branchId=...&period=...`
 * and renders two interactive Chart.js visuals:
 *   1. Daily Revenue Trend (Stacked Bar: POS Sales + Completed Repairs)
 *   2. Revenue by Payment Method (Doughnut: Cash, Card/Visa, E-Wallet)
 */
(() => {
  const configEl = document.getElementById("dashboardChartConfig");
  const revenueCanvas = document.getElementById("revenueTrendChart");
  const paymentCanvas = document.getElementById("paymentMethodChart");
  const paymentEmptyEl = document.getElementById("paymentEmptyState");

  if (!configEl || !revenueCanvas || !paymentCanvas) return;

  // Graceful fallback if offline and Chart.js CDN could not be loaded
  if (typeof Chart === "undefined") {
    if (paymentEmptyEl) {
      paymentEmptyEl.style.display = "block";
      paymentEmptyEl.textContent = "Chart library unavailable offline.";
    }
    return;
  }

  const branchId = configEl.dataset.branchId || "";
  const period = configEl.dataset.period || "30d";

  const params = new URLSearchParams({ period });
  if (branchId) {
    params.set("branchId", branchId);
  }

  function formatEgp(val) {
    return (
      Number(val || 0).toLocaleString("en-US", {
        minimumFractionDigits: 2,
        maximumFractionDigits: 2,
      }) + " EGP"
    );
  }

  async function loadCharts() {
    try {
      const res = await fetch(`/dashboard/api/charts?${params.toString()}`, {
        headers: { Accept: "application/json" },
      });
      if (!res.ok) return;
      const data = await res.json();

      // 1. Stacked Bar Chart: Daily POS Sales vs. Completed Repair Revenue
      new Chart(revenueCanvas, {
        type: "bar",
        data: {
          labels: data.dateLabels,
          datasets: [
            {
              label: "POS Sales (EGP)",
              data: data.dailySalesRevenue,
              backgroundColor: "#2563eb",
              borderRadius: 5,
              maxBarThickness: 38,
            },
            {
              label: "Repair Service (EGP)",
              data: data.dailyRepairRevenue,
              backgroundColor: "#16a34a",
              borderRadius: 5,
              maxBarThickness: 38,
            },
          ],
        },
        options: {
          responsive: true,
          maintainAspectRatio: false,
          plugins: {
            legend: {
              position: "bottom",
              labels: {
                boxWidth: 12,
                padding: 14,
                font: { size: 12, weight: "600" },
              },
            },
            tooltip: {
              callbacks: {
                label: (ctx) =>
                  `${ctx.dataset.label}: ${formatEgp(ctx.parsed.y)}`,
              },
            },
          },
          scales: {
            x: { stacked: true, grid: { display: false } },
            y: {
              stacked: true,
              beginAtZero: true,
              ticks: {
                callback: (v) => Number(v).toLocaleString("en-US"),
              },
            },
          },
        },
      });

      // 2. Doughnut Chart: Revenue Breakdown by Payment Method
      const totalPayments = (data.paymentTotals || []).reduce(
        (acc, v) => acc + Number(v || 0),
        0,
      );
      if (totalPayments <= 0) {
        paymentCanvas.style.display = "none";
        if (paymentEmptyEl) {
          paymentEmptyEl.style.display = "block";
        }
        return;
      }

      new Chart(paymentCanvas, {
        type: "doughnut",
        data: {
          labels: data.paymentLabels,
          datasets: [
            {
              data: data.paymentTotals,
              backgroundColor: ["#2563eb", "#0f172a", "#16a34a"],
              borderColor: "#ffffff",
              borderWidth: 2,
            },
          ],
        },
        options: {
          responsive: true,
          maintainAspectRatio: false,
          cutout: "62%",
          plugins: {
            legend: {
              position: "bottom",
              labels: {
                boxWidth: 12,
                padding: 14,
                font: { size: 12, weight: "600" },
              },
            },
            tooltip: {
              callbacks: {
                label: (ctx) => `${ctx.label}: ${formatEgp(ctx.parsed)}`,
              },
            },
          },
        },
      });
    } catch (err) {
      console.error("Failed to load dashboard charts:", err);
    }
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", loadCharts);
  } else {
    loadCharts();
  }
})();
