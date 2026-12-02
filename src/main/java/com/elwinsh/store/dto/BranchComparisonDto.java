package com.elwinsh.store.dto;

import java.math.BigDecimal;

/**
 * Per-branch performance row used on the Owner's multi-branch comparison table. Bundles sales
 * volume, retail revenue, repair revenue, estimated gross profit, and low-stock count.
 */
public class BranchComparisonDto {

    private final Long branchId;
    private final String branchNameEn;
    private final int salesCount;
    private final BigDecimal salesRevenue;
    private final BigDecimal repairRevenue;
    private final BigDecimal totalRevenue;
    private final BigDecimal estimatedProfit;
    private final int lowStockCount;

    public BranchComparisonDto(
            Long branchId,
            String branchNameEn,
            int salesCount,
            BigDecimal salesRevenue,
            BigDecimal repairRevenue,
            BigDecimal estimatedProfit,
            int lowStockCount) {
        this.branchId = branchId;
        this.branchNameEn = branchNameEn;
        this.salesCount = salesCount;
        this.salesRevenue = salesRevenue;
        this.repairRevenue = repairRevenue;
        this.totalRevenue = salesRevenue.add(repairRevenue);
        this.estimatedProfit = estimatedProfit;
        this.lowStockCount = lowStockCount;
    }

    public Long getBranchId() {
        return branchId;
    }

    public String getBranchNameEn() {
        return branchNameEn;
    }

    public int getSalesCount() {
        return salesCount;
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

    public int getLowStockCount() {
        return lowStockCount;
    }
}
