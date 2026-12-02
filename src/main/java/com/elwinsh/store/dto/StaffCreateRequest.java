package com.elwinsh.store.dto;

import com.elwinsh.store.entity.enums.Role;

/**
 * Form-backing DTO for creating a new staff account (`/dashboard/staff/new`). Plain-text `password`
 * is hashed via BCrypt inside `DashboardService` and never stored raw.
 */
public class StaffCreateRequest {

    private String username;
    private String password;
    private String fullName;
    private String email;
    private Role role;

    // Used by OWNER to assign a branch; ignored for MANAGER (server locks new staff to Manager's
    // branch)
    private Long branchId;

    public StaffCreateRequest() {}

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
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

    public Long getBranchId() {
        return branchId;
    }

    public void setBranchId(Long branchId) {
        this.branchId = branchId;
    }
}
