package com.storeflow.exception;

/**
 * Thrown when an operation is structurally valid but violates a domain rule
 * (e.g. creating an Employee under a Branch that is not {@code ACTIVE}).
 * Translated to HTTP 409 by {@link GlobalExceptionHandler}.
 */
public class BusinessRuleViolationException extends RuntimeException {

    /**
     * Creates the exception with a human-readable explanation.
     *
     * @param message description of which business rule was violated
     */
    public BusinessRuleViolationException(String message) {
        super(message);
    }
}
