package com.storeflow.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload to create a {@link com.storeflow.model.Category} under a Branch.
 *
 * @param name display name of the category; unique within its Branch.
 */
public record CategoryCreateRequest(

        @NotBlank(message = "name is required")
        String name
) {
}
