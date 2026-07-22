package com.storeflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * SUPER_ADMIN-driven password reset for an Owner who forgot their password
 * entirely. Does not require the old password.
 *
 * @param newPassword the new password, chosen by the SUPER_ADMIN performing the reset
 */
public record OwnerPasswordResetRequest(

        @NotBlank(message = "newPassword is required")
        @Size(min = 8, message = "newPassword must be at least 8 characters")
        String newPassword
) {
}
