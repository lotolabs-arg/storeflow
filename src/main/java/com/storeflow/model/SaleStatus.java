package com.storeflow.model;

/**
 * Lifecycle status of a {@link Sale}. StoreFlow never hard-deletes a Sale —
 * cancelling one moves it to {@link #CANCELLED} instead of removing the row,
 * preserving it for audit.
 */
public enum SaleStatus {

    /** The sale went through normally and is still in effect. */
    COMPLETED,

    /** The sale was cancelled; its stock and running-tab effects were reversed. */
    CANCELLED
}
