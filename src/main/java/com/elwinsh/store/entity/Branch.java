package com.elwinsh.store.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.Locale;

/**
 * Maps to the `branches` table (El Geish, El Fondoq, El Gomhoria in Zefta).
 *
 * <p>`@Entity` marks this class as a JPA database table representation. `@Table(name = "branches")`
 * links the singular Java class name to the plural MariaDB table name.
 */
@Entity
@Table(name = "branches")
public class Branch {

    // `@Id` marks the PRIMARY KEY.
    // `GenerationType.IDENTITY` delegates ID assignment to MariaDB's `AUTO_INCREMENT`.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name_en", nullable = false, unique = true, length = 100)
    private String nameEn;

    @Column(name = "name_ar", nullable = false, unique = true, length = 100)
    private String nameAr;

    @Column(name = "address_en", nullable = false, length = 255)
    private String addressEn;

    @Column(name = "address_ar", nullable = false, length = 255)
    private String addressAr;

    @Column(length = 20)
    private String phone;

    // `updatable = false` guarantees Hibernate never overwrites the creation timestamp on UPDATEs
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    // Required by JPA: Hibernate calls this empty no-arg constructor whenever it reads rows from
    // MariaDB
    public Branch() {}

    /**
     * JPA Lifecycle Hook — runs automatically right before Hibernate executes an `INSERT`.
     * Preferred over setting timestamps in the constructor, because constructors also run when
     * Hibernate instantiates existing rows from SELECT queries.
     */
    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }

    // Bilingual helper with automatic English fallback if Arabic is missing
    public String getLocalizedName(Locale locale) {
        if (locale != null
                && "ar".equals(locale.getLanguage())
                && nameAr != null
                && !nameAr.isBlank()) {
            return nameAr;
        }
        return nameEn;
    }

    public String getLocalizedAddress(Locale locale) {
        if (locale != null
                && "ar".equals(locale.getLanguage())
                && addressAr != null
                && !addressAr.isBlank()) {
            return addressAr;
        }
        return addressEn;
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

    public String getAddressEn() {
        return addressEn;
    }

    public void setAddressEn(String addressEn) {
        this.addressEn = addressEn;
    }

    public String getAddressAr() {
        return addressAr;
    }

    public void setAddressAr(String addressAr) {
        this.addressAr = addressAr;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
