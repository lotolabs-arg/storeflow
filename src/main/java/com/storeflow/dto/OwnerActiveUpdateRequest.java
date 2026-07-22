package com.storeflow.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Request payload to enable or disable an Owner's ability to log in, independent
 * of the lifecycle status of its Branch.
 *
 * @param active the new active flag value
 */
public record OwnerActiveUpdateRequest(

        @NotNull(message = "active is required")
        Boolean active
) {
}
