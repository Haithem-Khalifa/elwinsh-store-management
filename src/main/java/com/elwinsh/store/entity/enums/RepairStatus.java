package com.elwinsh.store.entity.enums;

/**
 * 5-stage repair workflow + CANCELLED, matching `repair_tickets.status`. Drives the progress bar on
 * `/store/track-repair` and the repair queue in `/pos/repairs`.
 */
public enum RepairStatus {
    RECEIVED,
    DIAGNOSING,
    IN_REPAIR,
    READY_FOR_PICKUP,
    COMPLETED,
    CANCELLED
}
