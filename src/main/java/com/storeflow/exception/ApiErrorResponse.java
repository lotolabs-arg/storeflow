package com.storeflow.exception;

import java.time.Instant;

/**
 * Uniform error body returned by {@link GlobalExceptionHandler} for any failed request.
 *
 * @param timestamp when the error was handled
 * @param status    HTTP status code
 * @param error     HTTP status reason phrase
 * @param message   human-readable explanation
 * @param path      request path that triggered the error
 */
public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path
) {
}
