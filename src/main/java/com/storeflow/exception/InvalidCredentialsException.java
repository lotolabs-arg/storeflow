package com.storeflow.exception;

/**
 * Thrown when a login attempt, or a password verification step within another
 * flow (e.g. self-service password change), does not match any account.
 * Translated to HTTP 401 by {@link GlobalExceptionHandler}.
 */
public class InvalidCredentialsException extends RuntimeException {

    /**
     * Creates the exception with a human-readable explanation.
     *
     * @param message description of the failed credential check
     */
    public InvalidCredentialsException(String message) {
        super(message);
    }
}
