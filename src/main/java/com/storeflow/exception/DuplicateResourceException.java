package com.storeflow.exception;

/**
 * Thrown when an operation would violate a uniqueness rule (e.g. a Branch with the
 * same ownerCUIL + fiscalAddress already exists). Translated to HTTP 409 by
 * {@link GlobalExceptionHandler}.
 */
public class DuplicateResourceException extends RuntimeException {

    /**
     * Creates the exception with a human-readable explanation.
     *
     * @param message description of which uniqueness rule was violated
     */
    public DuplicateResourceException(String message) {
        super(message);
    }
}
