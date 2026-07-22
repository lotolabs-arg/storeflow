package com.storeflow.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Credentials submitted to {@code POST /api/auth/login}.
 *
 * @param email    login email, checked against both Owner and Employee.
 * @param password plaintext password, checked against the matching hash.
 */
public record LoginRequest(

        @NotBlank(message = "email is required")
        String email,

        @NotBlank(message = "password is required")
        String password
) {
}
