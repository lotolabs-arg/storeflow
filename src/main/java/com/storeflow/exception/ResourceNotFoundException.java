package com.storeflow.exception;

/**
 * Thrown when a requested entity does not exist (e.g. lookup by id returns empty).
 * Translated to HTTP 404 by {@link GlobalExceptionHandler}.
 */
public class ResourceNotFoundException extends RuntimeException {

    /**
     * Creates the exception with a human-readable explanation.
     *
     * @param message description of which resource was not found
     */
    public ResourceNotFoundException(String message) {
        super(message);
    }
}
