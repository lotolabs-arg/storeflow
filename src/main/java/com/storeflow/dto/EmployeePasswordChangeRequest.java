package com.storeflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Self-service password change for an Employee. Requires the current password.
 *
 * @param oldPassword the Employee's current password, verified before applying the change
 * @param newPassword the new password to set
 */
public record EmployeePasswordChangeRequest(

        @NotBlank(message = "oldPassword is required")
        String oldPassword,

        @NotBlank(message = "newPassword is required")
        @Size(min = 8, message = "newPassword must be at least 8 characters")
        String newPassword
) {
}
