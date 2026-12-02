package com.elwinsh.store.repository;

import com.elwinsh.store.entity.Product;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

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

    @Query("SELECT p FROM Product p JOIN FETCH p.category WHERE p.id = :id")
    Optional<Product> findByIdWithCategory(@Param("id") Long id);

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
}
