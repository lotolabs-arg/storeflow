package com.storeflow.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Request payload to enable or disable an Employee's ability to log in.
 * This is the soft-delete mechanism for Employees — there is no hard delete.
 *
 * @param active the new active flag value
 */
public record EmployeeActiveUpdateRequest(

        @NotNull(message = "active is required")
        Boolean active
) {
}
