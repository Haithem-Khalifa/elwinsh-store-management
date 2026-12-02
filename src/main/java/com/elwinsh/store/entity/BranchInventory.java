package com.elwinsh.store.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Tracks live stock quantity, low-stock threshold, and last sale date for one Product at one
 * Branch.
 *
 * <p>`@UniqueConstraint` mirrors MariaDB's `uq_branch_product` rule so a branch can never have two
 * separate inventory rows for the same product.
 */
@Entity
@Table(
        name = "branch_inventory",
        uniqueConstraints =
                @UniqueConstraint(
                        name = "uq_branch_product",
                        columnNames = {"branch_id", "product_id"}))
public class BranchInventory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "branch_id", nullable = false)
    private Branch branch;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false)
    private int quantity = 0;

    @Column(name = "reorder_level", nullable = false)
    private int reorderLevel = 5;

    // Updated on every POS sale; compared against `store_settings.slow_moving_days` for slow-moving
    // alerts
    @Column(name = "last_sold_at")
    private LocalDateTime lastSoldAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public BranchInventory() {}

    @PrePersist
    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Domain helper (not a DB column). Because it starts with `is`, Thymeleaf reads it directly as
     * `${bi.lowStock}` on product-detail.html and dashboard alert tables.
     */
    public boolean isLowStock() {
        return this.quantity <= this.reorderLevel;
    }

    // Getters & Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Branch getBranch() {
        return branch;
    }

    public void setBranch(Branch branch) {
        this.branch = branch;
    }

    public Product getProduct() {
        return product;
    }

    public void setProduct(Product product) {
        this.product = product;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public int getReorderLevel() {
        return reorderLevel;
    }

    public void setReorderLevel(int reorderLevel) {
        this.reorderLevel = reorderLevel;
    }

    public LocalDateTime getLastSoldAt() {
        return lastSoldAt;
    }

    public void setLastSoldAt(LocalDateTime lastSoldAt) {
        this.lastSoldAt = lastSoldAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
