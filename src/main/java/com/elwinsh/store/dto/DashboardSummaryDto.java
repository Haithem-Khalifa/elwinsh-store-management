package com.elwinsh.store.dto;

import java.math.BigDecimal;

/**
 * Aggregated KPI snapshot for the Dashboard Overview screen (`/dashboard`). Computed in exact
 * `BigDecimal` math by `DashboardService` for the selected time window and branch scope.
 */
public class DashboardSummaryDto {

    private final BigDecimal salesRevenue;
    private final BigDecimal repairRevenue;
    private final BigDecimal totalRevenue;
    private final BigDecimal estimatedProfit;
    private final BigDecimal averageOrderValue;
    private final int salesCount;
    private final int completedRepairsCount;
    private final long activeRepairsCount;
    private final int lowStockCount;
    private final int slowMovingCount;
    private final int slowMovingDaysThreshold;

    public DashboardSummaryDto(
            BigDecimal salesRevenue,
            BigDecimal repairRevenue,
            BigDecimal estimatedProfit,
            BigDecimal averageOrderValue,
            int salesCount,
            int completedRepairsCount,
            long activeRepairsCount,
            int lowStockCount,
            int slowMovingCount,
            int slowMovingDaysThreshold) {
        this.salesRevenue = salesRevenue;
        this.repairRevenue = repairRevenue;
        this.totalRevenue = salesRevenue.add(repairRevenue);
        this.estimatedProfit = estimatedProfit;
        this.averageOrderValue = averageOrderValue;
        this.salesCount = salesCount;
        this.completedRepairsCount = completedRepairsCount;
        this.activeRepairsCount = activeRepairsCount;
        this.lowStockCount = lowStockCount;
        this.slowMovingCount = slowMovingCount;
        this.slowMovingDaysThreshold = slowMovingDaysThreshold;
    }

    public BigDecimal getSalesRevenue() {
        return salesRevenue;
    }

    public BigDecimal getRepairRevenue() {
        return repairRevenue;
    }

    public BigDecimal getTotalRevenue() {
        return totalRevenue;
    }

    public BigDecimal getEstimatedProfit() {
        return estimatedProfit;
    }

    public BigDecimal getAverageOrderValue() {
        return averageOrderValue;
    }

    public int getSalesCount() {
        return salesCount;
    }

    public int getCompletedRepairsCount() {
        return completedRepairsCount;
    }

    public long getActiveRepairsCount() {
        return activeRepairsCount;
    }

    public int getLowStockCount() {
        return lowStockCount;
    }

    public int getSlowMovingCount() {
        return slowMovingCount;
    }

    public int getSlowMovingDaysThreshold() {
        return slowMovingDaysThreshold;
    }
}
