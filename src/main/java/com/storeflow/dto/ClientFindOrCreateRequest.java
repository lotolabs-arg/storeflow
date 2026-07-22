package com.storeflow.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload for the lazy Client creation flow, used at checkout the
 * first time a customer is captured. If a Client already exists with the
 * given {@code whatsappNumber} within the Branch, it is returned as-is
 * (filling in {@code fullName} only if it was previously missing); otherwise
 * a new, lightweight Client is created.
 *
 * @param whatsappNumber WhatsApp contact number; the unification key.
 * @param fullName       customer's full name.
 */
public record ClientFindOrCreateRequest(

        @NotBlank(message = "whatsappNumber is required")
        String whatsappNumber,

        @NotBlank(message = "fullName is required")
        String fullName
) {
}
