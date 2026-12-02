package com.elwinsh.store.dto;

import com.elwinsh.store.entity.enums.RepairStatus;

import java.math.BigDecimal;

/**
 * Form-backing DTO for updating an active repair ticket's progress, technician assignment,
 * serial/warranty link, repair fee, and warranty coverage at `POST /pos/repairs/{id}/update`.
 */
public class RepairUpdateRequest {

    private RepairStatus status;
    private Long technicianId;
    private String serialNumber;
    private String issueDescription;
    private BigDecimal repairFee;
    private BigDecimal warrantyDiscount;

    // HTML checkboxes submit `true` when checked and omit the parameter when unchecked,
    // so Java's default `false` handles unchecked state cleanly with Spring's WebDataBinder.
    private boolean fullWarrantyCoverage;

    public RepairUpdateRequest() {}

    public RepairStatus getStatus() {
        return status;
    }

    public void setStatus(RepairStatus status) {
        this.status = status;
    }

    public Long getTechnicianId() {
        return technicianId;
    }

    public void setTechnicianId(Long technicianId) {
        this.technicianId = technicianId;
    }

    public String getSerialNumber() {
        return serialNumber;
    }

    public void setSerialNumber(String serialNumber) {
        this.serialNumber = serialNumber;
    }

    public String getIssueDescription() {
        return issueDescription;
    }

    public void setIssueDescription(String issueDescription) {
        this.issueDescription = issueDescription;
    }

    public BigDecimal getRepairFee() {
        return repairFee;
    }

    public void setRepairFee(BigDecimal repairFee) {
        this.repairFee = repairFee;
    }

    public BigDecimal getWarrantyDiscount() {
        return warrantyDiscount;
    }

    public void setWarrantyDiscount(BigDecimal warrantyDiscount) {
        this.warrantyDiscount = warrantyDiscount;
    }

    public boolean isFullWarrantyCoverage() {
        return fullWarrantyCoverage;
    }

    public void setFullWarrantyCoverage(boolean fullWarrantyCoverage) {
        this.fullWarrantyCoverage = fullWarrantyCoverage;
    }
}
