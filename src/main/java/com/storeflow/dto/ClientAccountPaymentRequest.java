package com.storeflow.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Request payload to record a Client's payment against their running-tab
 * balance.
 *
 * @param amount                the amount paid, must be greater than {@code 0}.
 * @param branchPaymentMethodId which {@link com.storeflow.model.BranchPaymentMethod} the money was collected through (never CURRENT_ACCOUNT).
 * @param referenceName         optional free-text reference (e.g. a transfer sender's name).
 */
public record ClientAccountPaymentRequest(

        @NotNull(message = "amount is required")
        @DecimalMin(value = "0.01", message = "amount must be greater than 0")
        BigDecimal amount,

        @NotNull(message = "branchPaymentMethodId is required")
        UUID branchPaymentMethodId,

        String referenceName
) {
}
