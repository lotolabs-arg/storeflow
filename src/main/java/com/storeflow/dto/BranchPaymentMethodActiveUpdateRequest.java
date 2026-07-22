package com.storeflow.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Request payload to enable or disable a
 * {@link com.storeflow.model.BranchPaymentMethod} at checkout. This is the
 * soft-delete mechanism for BranchPaymentMethod — rows are never removed.
 *
 * @param active the new active flag value
 */
public record BranchPaymentMethodActiveUpdateRequest(

        @NotNull(message = "active is required")
        Boolean active
) {
}
