package com.elwinsh.store.entity.enums;

/**
 * Staff roles matching MariaDB's `users.role` ENUM column.
 *
 * <p>WHY AN ENUM INSTEAD OF A STRING: The Java compiler enforces this exact list of constants — a
 * typo like "cashir" won't compile, and `switch` expressions (like in CustomAuthSuccessHandler)
 * warn you if any role is missed. Always stored with `@Enumerated(EnumType.STRING)` so reordering
 * values never corrupts DB rows.
 */
public enum Role {
    OWNER, // Full access across all 3 branches + global store_settings (branch_id = NULL)
    MANAGER, // Full dashboard, POS, and staff management scoped to one branch
    CASHIER, // POS sales checkout + repair ticket creation & pickup payment
    TECHNICIAN // Repair desk diagnostics, warranty verification, and repair status updates
}
