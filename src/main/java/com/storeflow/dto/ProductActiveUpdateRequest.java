package com.storeflow.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Request payload to enable or disable a {@link com.storeflow.model.Product}.
 * This is the soft-delete mechanism for Products — there is no hard delete.
 *
 * @param active the new active flag value
 */
public record ProductActiveUpdateRequest(

        @NotNull(message = "active is required")
        Boolean active
) {
}
