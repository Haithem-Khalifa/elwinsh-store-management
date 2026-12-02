package com.elwinsh.store.repository;

import com.elwinsh.store.entity.Branch;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Data access layer for the `branches` table.
 *
 * <p>WHY THIS IS AN INTERFACE WITH NO IMPLEMENTATION CLASS: Extending `JpaRepository<Branch, Long>`
 * tells Spring Data JPA to automatically generate a working proxy class at startup with
 * `findAll()`, `findById()`, `save()`, `deleteById()`, and `count()` already implemented. The
 * second type argument (`Long`) matches `Branch.id`.
 */
public interface BranchRepository extends JpaRepository<Branch, Long> {

    // Derived Query Method: Spring parses the method name at startup into:
    // SELECT * FROM branches ORDER BY id ASC
    // Guarantees Branch 1, Branch 2, Branch 3 always render in consistent order on dropdowns &
    // cards.
    List<Branch> findAllByOrderByIdAsc();
}
