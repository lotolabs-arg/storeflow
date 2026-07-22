package com.storeflow.security;

/**
 * The three authentication roles supported by StoreFlow.
 */
public enum Role {

    /** Platform-wide administrator, authenticated via Google OAuth2. */
    SUPER_ADMIN,

    /** Principal user of a single Branch, authenticated via JWT (email/password). */
    OWNER,

    /** Subordinate user of a single Branch, authenticated via JWT (email/password). */
    EMPLOYEE
}
