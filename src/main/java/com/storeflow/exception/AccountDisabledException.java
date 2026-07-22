package com.storeflow.exception;

/**
 * Thrown when a login attempt matches valid credentials but the account has
 * been deactivated. Translated to HTTP 403 by {@link GlobalExceptionHandler}.
 */
public class AccountDisabledException extends RuntimeException {

    /**
     * Creates the exception with a human-readable explanation.
     *
     * @param message description of which account is disabled
     */
    public AccountDisabledException(String message) {
        super(message);
    }
}
