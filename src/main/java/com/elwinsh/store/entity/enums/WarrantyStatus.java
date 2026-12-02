package com.elwinsh.store.entity.enums;

/**
 * Lifecycle state of a registered device warranty matching `warranties.status`. Note:
 * `Warranty.isCurrentlyValid()` also checks `endDate` dynamically against today's date.
 */
public enum WarrantyStatus {
    ACTIVE,
    EXPIRED,
    VOID
}
