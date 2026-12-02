package com.elwinsh.store.repository;

import com.elwinsh.store.entity.SaleItem;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Data access layer for individual receipt line items (`sale_items`). Note: Saving a `Sale` usually
 * cascades and saves its `SaleItem`s automatically (`CascadeType.ALL`), so this repository is
 * mainly used for direct line-item lookups and analytics.
 */
public interface SaleItemRepository extends JpaRepository<SaleItem, Long> {

    List<SaleItem> findBySaleId(Long saleId);
}
