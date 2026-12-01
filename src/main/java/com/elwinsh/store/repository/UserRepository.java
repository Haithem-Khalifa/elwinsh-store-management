package com.elwinsh.store.repository;

import com.elwinsh.store.entity.User;
import com.elwinsh.store.entity.enums.Role;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    @Query("SELECT u FROM User u LEFT JOIN FETCH u.branch WHERE u.username = :username")
    Optional<User> findByUsernameWithBranch(@Param("username") String username);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    @Query("SELECT u FROM User u LEFT JOIN FETCH u.branch ORDER BY u.role, u.fullName")
    List<User> findAllWithBranch();

    @Query(
            "SELECT u FROM User u LEFT JOIN FETCH u.branch WHERE u.branch.id = :branchId ORDER BY"
                + " u.role, u.fullName")
    List<User> findByBranchIdWithBranch(@Param("branchId") Long branchId);

    List<User> findByBranchIdAndRoleAndActiveTrue(Long branchId, Role role);
}
