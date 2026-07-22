package com.storeflow.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload to rename an existing {@link com.storeflow.model.Category}.
 *
 * @param name new display name; unique within its Branch.
 */
public record CategoryUpdateRequest(

        @NotBlank(message = "name is required")
        String name
) {
}
