package com.storeflow.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Owner data nested inside {@link BranchRequest} when onboarding a new branch.
 * A Branch and its Owner are always created together in a single transaction.
 *
 * @param fullName        full name of the branch's principal user
 * @param email           login email; unique among Owners
 * @param password        plaintext password, hashed before persisting
 * @param telephoneNumber contact phone number
 */
public record OwnerCreateRequest(

        @NotBlank(message = "fullName is required")
        String fullName,

        @NotBlank(message = "email is required")
        @Email(message = "email must be a valid address")
        String email,

        @NotBlank(message = "password is required")
        @Size(min = 8, message = "password must be at least 8 characters")
        String password,

        @NotBlank(message = "telephoneNumber is required")
        String telephoneNumber
) {
}
