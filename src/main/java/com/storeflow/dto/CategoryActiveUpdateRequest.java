package com.storeflow.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Request payload to enable or disable a {@link com.storeflow.model.Category}.
 * This is the soft-delete mechanism for Categories — there is no hard delete.
 *
 * @param active the new active flag value
 */
public record CategoryActiveUpdateRequest(

        @NotNull(message = "active is required")
        Boolean active
) {
}
