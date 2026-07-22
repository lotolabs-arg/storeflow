package com.storeflow.exception;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.stream.Collectors;

/**
 * Central translation point from exceptions thrown anywhere in the service layer
 * into a uniform {@link ApiErrorResponse} JSON body.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Handles a missing-resource lookup, logging it as a warning since it is an
     * expected, client-triggerable outcome rather than a system failure.
     *
     * @param ex      the thrown exception
     * @param request the failing HTTP request
     * @return a 404 response body describing the missing resource
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        log.warn("[WARN] [NOT_FOUND] path={}, message={}", request.getRequestURI(), ex.getMessage());
        return build(HttpStatus.NOT_FOUND, ex.getMessage(), request);
    }

    /**
     * Handles a uniqueness-rule violation, logging it as a warning since it is an
     * expected, client-triggerable outcome rather than a system failure.
     *
     * @param ex      the thrown exception
     * @param request the failing HTTP request
     * @return a 409 response body describing the conflict
     */
    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<ApiErrorResponse> handleDuplicate(DuplicateResourceException ex, HttpServletRequest request) {
        log.warn("[WARN] [CONFLICT] path={}, message={}", request.getRequestURI(), ex.getMessage());
        return build(HttpStatus.CONFLICT, ex.getMessage(), request);
    }

    /**
     * Handles a domain business-rule violation (e.g. acting on a Branch that is
     * not ACTIVE), logging it as a warning since it is an expected,
     * client-triggerable outcome rather than a system failure.
     *
     * @param ex      the thrown exception
     * @param request the failing HTTP request
     * @return a 409 response body describing the violated rule
     */
    @ExceptionHandler(BusinessRuleViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleBusinessRule(BusinessRuleViolationException ex, HttpServletRequest request) {
        log.warn("[WARN] [BUSINESS_RULE] path={}, message={}", request.getRequestURI(), ex.getMessage());
        return build(HttpStatus.CONFLICT, ex.getMessage(), request);
    }

    /**
     * Handles a failed login or password verification, logging it as a warning
     * without echoing back which part (email or password) was wrong.
     *
     * @param ex      the thrown exception
     * @param request the failing HTTP request
     * @return a 401 response body
     */
    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidCredentials(InvalidCredentialsException ex, HttpServletRequest request) {
        log.warn("[WARN] [INVALID_CREDENTIALS] path={}, message={}", request.getRequestURI(), ex.getMessage());
        return build(HttpStatus.UNAUTHORIZED, ex.getMessage(), request);
    }

    /**
     * Handles a login attempt against a deactivated account.
     *
     * @param ex      the thrown exception
     * @param request the failing HTTP request
     * @return a 403 response body
     */
    @ExceptionHandler(AccountDisabledException.class)
    public ResponseEntity<ApiErrorResponse> handleAccountDisabled(AccountDisabledException ex, HttpServletRequest request) {
        log.warn("[WARN] [ACCOUNT_DISABLED] path={}, message={}", request.getRequestURI(), ex.getMessage());
        return build(HttpStatus.FORBIDDEN, ex.getMessage(), request);
    }

    /**
     * Handles an authorization failure raised by {@code @PreAuthorize} or by a
     * service-layer ownership check (e.g. an Owner reaching for an Employee
     * that belongs to a different Branch).
     *
     * @param ex      the thrown exception
     * @param request the failing HTTP request
     * @return a 403 response body
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        log.warn("[WARN] [ACCESS_DENIED] path={}, message={}", request.getRequestURI(), ex.getMessage());
        return build(HttpStatus.FORBIDDEN, "You are not authorized to perform this action", request);
    }

    /**
     * Handles Jakarta Bean Validation failures on request bodies, flattening every
     * field error into a single readable message.
     *
     * @param ex      the thrown exception
     * @param request the failing HTTP request
     * @return a 400 response body listing every failed field
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        log.warn("[WARN] [VALIDATION] path={}, message={}", request.getRequestURI(), message);
        return build(HttpStatus.BAD_REQUEST, message, request);
    }

    /**
     * Catch-all for any exception not handled more specifically above. Logged at
     * error level with the full stack trace, since this indicates an unexpected
     * system failure rather than an expected business outcome.
     *
     * @param ex      the thrown exception
     * @param request the failing HTTP request
     * @return a 500 response body with a generic message
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("[ERROR] [FAIL] path={}, unhandled exception", request.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error", request);
    }

    /**
     * Assembles the uniform error body shared by every handler above.
     *
     * @param status  the HTTP status to respond with
     * @param message the human-readable explanation
     * @param request the failing HTTP request
     * @return a fully populated response entity
     */
    private ResponseEntity<ApiErrorResponse> build(HttpStatus status, String message, HttpServletRequest request) {
        ApiErrorResponse body = new ApiErrorResponse(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                message,
                request.getRequestURI()
        );
        return ResponseEntity.status(status).body(body);
    }
}
