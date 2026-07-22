package com.storeflow.model;

/**
 * Payment method a {@link BranchPaymentMethod} configures a surcharge or
 * discount percentage for.
 */
public enum PaymentType {

    /** Physical cash. */
    CASH,

    /** Debit card. */
    DEBIT,

    /** Credit card. */
    CREDIT,

    /** Bank transfer. */
    TRANSFER,

    /** Client running tab ({@link Client#getHasCurrentAccount()}). */
    CURRENT_ACCOUNT
}
