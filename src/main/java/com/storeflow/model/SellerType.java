package com.storeflow.model;

/**
 * Who made a {@link Sale}: its principal {@link Owner} or a subordinate
 * {@link Employee}. Intentionally excludes SUPER_ADMIN — that role has no
 * Branch to sell from and cannot operate the POS.
 */
public enum SellerType {

    /** The Branch's principal user made the sale. */
    OWNER,

    /** A subordinate user of the Branch made the sale. */
    EMPLOYEE
}
