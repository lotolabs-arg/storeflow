package com.storeflow.model;

/**
 * Lifecycle status of a {@link Branch}.
 * <p>
 * StoreFlow never hard-deletes tenant data — a Branch is deactivated by moving it
 * to {@link #SUSPENDED} or {@link #CLOSED} instead of removing the row.
 */
public enum BranchStatus {

    /** Branch is operating normally; POS and all modules are usable. */
    ACTIVE,

    /** Branch is temporarily disabled (e.g. non-payment); typically read-only. */
    SUSPENDED,

    /** Branch is permanently shut down. Terminal state. */
    CLOSED
}
