package com.elwinsh.store.repository;

import com.elwinsh.store.entity.User;
import com.elwinsh.store.entity.enums.Role;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Data access layer for staff accounts (`users`).
 *
 * <p>WHY WE USE `LEFT JOIN FETCH u.branch` HERE: 1. `User.branch` is `FetchType.LAZY` and
 * `open-in-view=false`, so reading `user.getBranch()` outside a query would throw
 * `LazyInitializationException` unless fetched upfront. 2. It MUST be `LEFT JOIN FETCH` (not plain
 * `JOIN FETCH`) because the OWNER has `branch_id = NULL`. A regular `JOIN FETCH` acts like an SQL
 * INNER JOIN and would silently hide the Owner account!
 */
public interface UserRepository extends JpaRepository<User, Long> {

    // Used by CustomUserDetailsService during login.
    // Returns Optional<User> so missing usernames are handled explicitly via `.orElseThrow(...)`.
    // Note: `@Query` uses JPQL (Java class `User` and field `u.branch`), NOT raw SQL table/column
    // names.
    @Query("SELECT u FROM User u LEFT JOIN FETCH u.branch WHERE u.username = :username")
    Optional<User> findByUsernameWithBranch(@Param("username") String username);

    // Lightweight boolean checks (used in Phase 7 when validating new staff forms to prevent
    // duplicate errors)
    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    // Used by Owner dashboard to list all staff across all 3 branches
    @Query("SELECT u FROM User u LEFT JOIN FETCH u.branch ORDER BY u.role, u.fullName")
    List<User> findAllWithBranch();

    // Used by Branch Manager dashboard to list staff belonging strictly to their own branch
    @Query(
            "SELECT u FROM User u LEFT JOIN FETCH u.branch WHERE u.branch.id = :branchId ORDER BY"
                + " u.role, u.fullName")
    List<User> findByBranchIdWithBranch(@Param("branchId") Long branchId);

    // Derived query with 3 conditions: finds active technicians (or cashiers) at one specific
    // branch
    List<User> findByBranchIdAndRoleAndActiveTrue(Long branchId, Role role);
}
