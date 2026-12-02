package com.elwinsh.store.entity;

import com.elwinsh.store.entity.enums.Role;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * Maps to the `users` table (staff accounts). Wrapped by `CustomUserDetails` during Spring Security
 * authentication.
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    // Stores the one-way BCrypt hash — plain-text passwords are never saved in MariaDB
    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(unique = true, length = 100)
    private String email;

    // EnumType.STRING writes "CASHIER"/"OWNER" instead of fragile integer positions (0, 1, 2...)
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    /**
     * Many users can belong to one branch. - `FetchType.LAZY` prevents Hibernate from silently
     * joining `branches` on every User query; when we DO need the branch (like at login), we
     * explicitly pull it via `LEFT JOIN FETCH`. - Nullable (`optional = true` by default) because
     * OWNER accounts oversee all 3 branches (`branch_id = NULL`).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "branch_id")
    private Branch branch;

    // Soft-delete flag: deactivated staff stay in DB to preserve foreign keys on past
    // sales/repairs,
    // while `CustomUserDetails.isEnabled()` blocks them from logging in.
    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public User() {}

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }

    // Getters & Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public Branch getBranch() {
        return branch;
    }

    public void setBranch(Branch branch) {
        this.branch = branch;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
