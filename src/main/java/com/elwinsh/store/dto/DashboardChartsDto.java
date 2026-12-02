package com.elwinsh.store.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * JSON payload returned by `GET /dashboard/api/charts` and consumed by `dashboard-charts.js`.
 *
 * <p>WHY A DEDICATED JSON ENDPOINT INSTEAD OF INJECTING ARRAYS INTO THYMELEAF `<script>`: Keeping
 * chart data in a clean Spring `@ResponseBody` endpoint avoids fragile Thymeleaf JavaScript inline
 * escaping (`[[${...}]]`) and guarantees Chart.js receives valid JSON numbers.
 */
public class DashboardChartsDto {

    // X-axis date labels for the Daily Revenue Trend chart (e.g., ["26 Nov", "27 Nov", ...])
    private final List<String> dateLabels;
    private final List<BigDecimal> dailySalesRevenue;
    private final List<BigDecimal> dailyRepairRevenue;

    // Labels & totals for the Payment Method Doughnut chart (["Cash", "Card", "E-Wallet"])
    private final List<String> paymentLabels;
    private final List<BigDecimal> paymentTotals;

    public DashboardChartsDto(
            List<String> dateLabels,
            List<BigDecimal> dailySalesRevenue,
            List<BigDecimal> dailyRepairRevenue,
            List<String> paymentLabels,
            List<BigDecimal> paymentTotals) {
        this.dateLabels = dateLabels;
        this.dailySalesRevenue = dailySalesRevenue;
        this.dailyRepairRevenue = dailyRepairRevenue;
        this.paymentLabels = paymentLabels;
        this.paymentTotals = paymentTotals;
    }

    public List<String> getDateLabels() {
        return dateLabels;
    }

    public List<BigDecimal> getDailySalesRevenue() {
        return dailySalesRevenue;
    }

    public List<BigDecimal> getDailyRepairRevenue() {
        return dailyRepairRevenue;
    }

    public List<String> getPaymentLabels() {
        return paymentLabels;
    }

    public List<BigDecimal> getPaymentTotals() {
        return paymentTotals;
    }
}
