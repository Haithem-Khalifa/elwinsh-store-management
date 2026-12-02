package com.elwinsh.store.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * Master catalog item shared across all 3 branches (per-branch stock lives in `BranchInventory`).
 */
@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String sku;

    @Column(name = "name_en", nullable = false, length = 150)
    private String nameEn;

    // Nullable so managers can add products quickly in English; `getLocalizedName` falls back
    // automatically
    @Column(name = "name_ar", length = 150)
    private String nameAr;

    @Column(nullable = false, length = 80)
    private String brand;

    // `optional = false` (Java/JPA level) + `nullable = false` (SQL level) enforce that every
    // Product has a Category
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    /**
     * WHY `BigDecimal` INSTEAD OF `double`: Binary floating-point types (`double`/`float`) suffer
     * from base-2 rounding bugs (e.g., 0.1 + 0.2 != 0.3). `BigDecimal` stores exact base-10
     * decimals matching MariaDB's `DECIMAL(10, 2)` (`precision = 10` total digits, `scale = 2`
     * digits after the decimal point).
     */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    // Internal wholesale cost used for profit margin analytics on the Management Dashboard
    @Column(name = "cost_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal costPrice;

    // 0 means no warranty (e.g., phone cases/wallets); > 0 triggers warranty creation at POS
    // checkout
    @Column(name = "warranty_months", nullable = false)
    private int warrantyMonths = 0;

    // `columnDefinition = "TEXT"` tells Hibernate's `ddl-auto=validate` to expect MariaDB TEXT
    // instead of VARCHAR(255)
    @Column(name = "specs_en", columnDefinition = "TEXT")
    private String specsEn;

    @Column(name = "specs_ar", columnDefinition = "TEXT")
    private String specsAr;

    @Column(name = "image_url", length = 255)
    private String imageUrl;

    // Soft-delete flag: hides discontinued products from the Online Store without breaking
    // historical sale_items
    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public Product() {}

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }

    public String getLocalizedName(Locale locale) {
        if (locale != null
                && "ar".equals(locale.getLanguage())
                && nameAr != null
                && !nameAr.isBlank()) {
            return nameAr;
        }
        return nameEn;
    }

    public String getLocalizedSpecs(Locale locale) {
        if (locale != null
                && "ar".equals(locale.getLanguage())
                && specsAr != null
                && !specsAr.isBlank()) {
            return specsAr;
        }
        return specsEn;
    }

    // Getters & Setters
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

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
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

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
