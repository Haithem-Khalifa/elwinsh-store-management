package com.elwinsh.store.repository;

import com.elwinsh.store.entity.Category;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Data access layer for master product categories (`categories`). */
public interface CategoryRepository extends JpaRepository<Category, Long> {

    // Keeps category pills on the Online Store in fixed ID order (Smartphones, Accessories, Audio,
    // etc.)
    List<Category> findAllByOrderByIdAsc();
}
