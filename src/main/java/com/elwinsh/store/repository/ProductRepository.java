package com.elwinsh.store.repository;

import com.elwinsh.store.entity.Product;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Data access layer for the master product catalog (`products`).
 *
 * <p>Notice we use plain `JOIN FETCH p.category` (inner join) because every Product is guaranteed
 * to have a non-null `category_id` (`optional = false`).
 */
public interface ProductRepository extends JpaRepository<Product, Long> {

    // Exact SKU lookup (used by POS barcode/SKU scanner & catalog management)
    Optional<Product> findBySku(String sku);

    boolean existsBySku(String sku);

    @Query(
            "SELECT p FROM Product p JOIN FETCH p.category WHERE p.active = true ORDER BY p.nameEn"
                    + " ASC")
    List<Product> findAllActiveWithCategory();

    @Query(
            "SELECT p FROM Product p JOIN FETCH p.category WHERE p.active = true AND p.category.id"
                    + " = :categoryId ORDER BY p.nameEn ASC")
    List<Product> findActiveByCategoryId(@Param("categoryId") Long categoryId);

    // Loads one product + its category in 1 query for `/store/products/{id}`
    @Query("SELECT p FROM Product p JOIN FETCH p.category WHERE p.id = :id")
    Optional<Product> findByIdWithCategory(@Param("id") Long id);

    /**
     * Flexible Online Store search query (added in Phase 5).
     *
     * <p>HOW THE OPTIONAL-PARAMETER TRICK WORKS: - If `:categoryId` is null, `:categoryId IS NULL`
     * evaluates to TRUE and skips category filtering. - If `:query` is null, `:query IS NULL`
     * evaluates to TRUE and skips text search. - `LOWER(...) LIKE LOWER(CONCAT('%', :query, '%'))`
     * performs case-insensitive partial matching across English name, Arabic name, and brand. -
     * `COALESCE(p.nameAr, '')` safely replaces NULL Arabic names with an empty string before
     * `LOWER()`.
     */
    @Query(
            "SELECT p FROM Product p JOIN FETCH p.category "
                    + "WHERE p.active = true "
                    + "AND (:categoryId IS NULL OR p.category.id = :categoryId) "
                    + "AND (:query IS NULL "
                    + "     OR LOWER(p.nameEn) LIKE LOWER(CONCAT('%', :query, '%')) "
                    + "     OR LOWER(COALESCE(p.nameAr, '')) LIKE LOWER(CONCAT('%', :query, '%')) "
                    + "     OR LOWER(p.brand) LIKE LOWER(CONCAT('%', :query, '%'))) "
                    + "ORDER BY p.nameEn ASC")
    List<Product> searchActiveProducts(
            @Param("categoryId") Long categoryId, @Param("query") String query);

    // Management catalog table: loads ALL products (both active and soft-deleted/inactive) with
    // their category
    // so Managers/Owner can reactivate discontinued products without touching MariaDB manually.
    @Query("SELECT p FROM Product p JOIN FETCH p.category ORDER BY p.active DESC, p.nameEn ASC")
    List<Product> findAllWithCategoryForManagement();
}
