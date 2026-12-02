package com.elwinsh.store.dto;

import com.elwinsh.store.entity.Product;

import java.math.BigDecimal;

/**
 * Form-backing DTO for creating and editing master catalog products (`/dashboard/products/**`).
 *
 * <p>WHY A DTO INSTEAD OF BINDING DIRECTLY TO `Product`: - `Product` holds a `Category` object
 * reference, while an HTML `<select>` submits a plain `categoryId` (`Long`). - Prevents accidental
 * mass-assignment of internal fields like `createdAt` or `active`.
 */
public class ProductFormDto {

    private Long id;
    private String sku;
    private String nameEn;
    private String nameAr;
    private String brand;
    private Long categoryId;
    private BigDecimal price;
    private BigDecimal costPrice;
    private int warrantyMonths = 0;
    private String specsEn;
    private String specsAr;
    private String imageUrl;

    public ProductFormDto() {}

    // Convenience factory used when opening the "Edit Product" form to pre-fill existing values
    public static ProductFormDto fromEntity(Product p) {
        ProductFormDto dto = new ProductFormDto();
        dto.setId(p.getId());
        dto.setSku(p.getSku());
        dto.setNameEn(p.getNameEn());
        dto.setNameAr(p.getNameAr());
        dto.setBrand(p.getBrand());
        dto.setCategoryId(p.getCategory() != null ? p.getCategory().getId() : null);
        dto.setPrice(p.getPrice());
        dto.setCostPrice(p.getCostPrice());
        dto.setWarrantyMonths(p.getWarrantyMonths());
        dto.setSpecsEn(p.getSpecsEn());
        dto.setSpecsAr(p.getSpecsAr());
        dto.setImageUrl(p.getImageUrl());
        return dto;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getSku() {
        return sku;
    }

    public void setSku(String sku) {
        this.sku = sku;
    }

    public String getNameEn() {
        return nameEn;
    }

    public void setNameEn(String nameEn) {
        this.nameEn = nameEn;
    }

    public String getNameAr() {
        return nameAr;
    }

    public void setNameAr(String nameAr) {
        this.nameAr = nameAr;
    }

    public String getBrand() {
        return brand;
    }

    public void setBrand(String brand) {
        this.brand = brand;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public BigDecimal getCostPrice() {
        return costPrice;
    }

    public void setCostPrice(BigDecimal costPrice) {
        this.costPrice = costPrice;
    }

    public int getWarrantyMonths() {
        return warrantyMonths;
    }

    public void setWarrantyMonths(int warrantyMonths) {
        this.warrantyMonths = warrantyMonths;
    }

    public String getSpecsEn() {
        return specsEn;
    }

    public void setSpecsEn(String specsEn) {
        this.specsEn = specsEn;
    }

    public String getSpecsAr() {
        return specsAr;
    }

    public void setSpecsAr(String specsAr) {
        this.specsAr = specsAr;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }
}
