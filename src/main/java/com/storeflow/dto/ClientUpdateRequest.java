package com.storeflow.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Request payload to complete a {@link com.storeflow.model.Client}'s profile
 * and manage its running-tab eligibility. Does not touch
 * {@code whatsappNumber} (immutable unification key) or
 * {@code currentAccountAmount} (managed internally by the sales/payments flow).
 *
 * @param fullName            customer's full name.
 * @param clientDNI           national ID number; optional, unique within the Branch when present.
 * @param hasCurrentAccount   whether this Client is allowed to buy on a running tab.
 * @param currentAccountLimit maximum allowed running-tab balance; {@code null} means no limit.
 */
public record ClientUpdateRequest(

        @NotBlank(message = "fullName is required")
        String fullName,

        String clientDNI,

        @NotNull(message = "hasCurrentAccount is required")
        Boolean hasCurrentAccount,

        @DecimalMin(value = "0.0", message = "currentAccountLimit must not be negative")
        BigDecimal currentAccountLimit
) {
}
