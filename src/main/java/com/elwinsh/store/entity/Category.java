package com.elwinsh.store.entity;

import jakarta.persistence.*;

import java.util.Locale;

/**
 * Master product categories (Smartphones, Accessories, Audio & Earbuds, Smart Watches, Tablets).
 */
@Entity
@Table(name = "categories")
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name_en", nullable = false, unique = true, length = 80)
    private String nameEn;

    @Column(name = "name_ar", nullable = false, unique = true, length = 80)
    private String nameAr;

    public Category() {}

    public String getLocalizedName(Locale locale) {
        if (locale != null
                && "ar".equals(locale.getLanguage())
                && nameAr != null
                && !nameAr.isBlank()) {
            return nameAr;
        }
        return nameEn;
    }

    // Getters & Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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
}
