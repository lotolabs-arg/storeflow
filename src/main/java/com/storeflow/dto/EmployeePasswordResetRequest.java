package com.storeflow.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Owner- or SUPER_ADMIN-driven password reset for an Employee who forgot their
 * password entirely. Does not require the old password.
 *
 * @param newPassword the new password, chosen by whoever performs the reset
 */
public record EmployeePasswordResetRequest(

        @NotBlank(message = "newPassword is required")
        @Size(min = 8, message = "newPassword must be at least 8 characters")
        String newPassword
) {
}
