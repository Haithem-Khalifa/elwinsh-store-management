package com.elwinsh.store.security;

import com.elwinsh.store.entity.User;
import com.elwinsh.store.entity.enums.Role;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * Adapter between our MariaDB `User` entity and Spring Security's `UserDetails` contract.
 *
 * <p>WHY WE COPY FIELDS INSTEAD OF STORING `private User user`: Spring Security keeps this object
 * inside the HTTP Session for the whole login duration. Storing a live JPA entity in the session
 * risks LazyInitializationException on later requests (because our DB session closes after each
 * request with open-in-view=false) and accidental mutations. Immutable `final` fields are
 * lightweight, thread-safe, and completely detached from Hibernate.
 */
public class CustomUserDetails implements UserDetails {

    private final Long id;
    private final String username;
    private final String password;
    private final String fullName;
    private final Role role;

    // Cached branch context so controllers/views know the user's branch without hitting MariaDB
    // again.
    // Remains null for OWNER (who oversees all 3 branches).
    private final Long branchId;
    private final String branchNameEn;
    private final String branchNameAr;

    // Maps to our soft-delete flag (users.active). Checked automatically by Spring via isEnabled().
    private final boolean active;

    public CustomUserDetails(User user) {
        this.id = user.getId();
        this.username = user.getUsername();
        this.password = user.getPasswordHash();
        this.fullName = user.getFullName();
        this.role = user.getRole();
        this.active = user.isActive();

        if (user.getBranch() != null) {
            this.branchId = user.getBranch().getId();
            this.branchNameEn = user.getBranch().getNameEn();
            this.branchNameAr = user.getBranch().getNameAr();
        } else {
            // OWNER accounts have branch_id = NULL in MariaDB
            this.branchId = null;
            this.branchNameEn = "All Branches";
            this.branchNameAr = "جميع الفروع";
        }
    }

    // --- Custom helpers used by Controllers (via @AuthenticationPrincipal) & Thymeleaf navbars ---
    public Long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public Role getRole() {
        return role;
    }

    public Long getBranchId() {
        return branchId;
    }

    public String getBranchNameEn() {
        return branchNameEn;
    }

    public String getBranchNameAr() {
        return branchNameAr;
    }

    public String getLocalizedBranchName(Locale locale) {
        if (locale != null && "ar".equals(locale.getLanguage()) && branchNameAr != null) {
            return branchNameAr;
        }
        return branchNameEn;
    }

    // --- Required Spring Security UserDetails methods ---

    /**
     * IMPORTANT: SecurityConfig's `.hasRole("OWNER")` automatically checks for `"ROLE_OWNER"`.
     * Prefixing our Role enum with `"ROLE_"` here makes `.hasRole(...)` and `.hasAnyRole(...)`
     * work.
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    /**
     * Soft-delete enforcement: if an Owner/Manager sets `active = false` on a staff member, Spring
     * Security automatically blocks them from logging in with zero extra code.
     */
    @Override
    public boolean isEnabled() {
        return active;
    }

    // Returning true because El Winsh does not use account expiration or lockout timers
    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }
}
