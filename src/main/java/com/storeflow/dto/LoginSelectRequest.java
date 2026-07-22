package com.storeflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * Follow-up call to {@code POST /api/auth/login/select}, used when the initial
 * login matched more than one account (the same email valid for both an Owner
 * and an Employee in different branches). Re-validates the credentials rather
 * than trusting {@code accountId} alone.
 *
 * @param email     the same login email submitted to {@code /login}.
 * @param password  the same password submitted to {@code /login}.
 * @param accountId the account the user picked from the disambiguation list.
 */
public record LoginSelectRequest(

        @NotBlank(message = "email is required")
        String email,

        @NotBlank(message = "password is required")
        String password,

        @NotNull(message = "accountId is required")
        UUID accountId
) {
}
