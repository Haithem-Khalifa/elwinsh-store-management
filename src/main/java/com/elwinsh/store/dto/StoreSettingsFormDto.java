package com.elwinsh.store.dto;

import java.math.BigDecimal;

/**
 * Form-backing DTO for the Owner-only Global Settings screen (`/dashboard/owner/settings`). Maps
 * the 4 key-value rows inside MariaDB's `store_settings` table into strongly typed fields.
 */
public class StoreSettingsFormDto {

    private BigDecimal taxRate;
    private int slowMovingDays;
    private String receiptFooterEn;
    private String receiptFooterAr;

    public StoreSettingsFormDto() {}

    public BigDecimal getTaxRate() {
        return taxRate;
    }

    public void setTaxRate(BigDecimal taxRate) {
        this.taxRate = taxRate;
    }

    public int getSlowMovingDays() {
        return slowMovingDays;
    }

    public void setSlowMovingDays(int slowMovingDays) {
        this.slowMovingDays = slowMovingDays;
    }

    public String getReceiptFooterEn() {
        return receiptFooterEn;
    }

    public void setReceiptFooterEn(String receiptFooterEn) {
        this.receiptFooterEn = receiptFooterEn;
    }

    public String getReceiptFooterAr() {
        return receiptFooterAr;
    }

    public void setReceiptFooterAr(String receiptFooterAr) {
        this.receiptFooterAr = receiptFooterAr;
    }
}
