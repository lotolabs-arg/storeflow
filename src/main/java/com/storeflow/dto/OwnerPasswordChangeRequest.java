package com.storeflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Self-service password change for an Owner. Requires the current password.
 *
 * @param oldPassword the Owner's current password, verified before applying the change
 * @param newPassword the new password to set
 */
public record OwnerPasswordChangeRequest(

        @NotBlank(message = "oldPassword is required")
        String oldPassword,

        @NotBlank(message = "newPassword is required")
        @Size(min = 8, message = "newPassword must be at least 8 characters")
        String newPassword
) {
}
