package com.storeflow.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * Request payload to change a {@link com.storeflow.model.BranchPaymentMethod}'s
 * surcharge/discount percentage and direction. Rows are never created or
 * removed through this endpoint — one row per {@link com.storeflow.model.PaymentType}
 * already exists, seeded when the Branch was created.
 *
 * @param percentage  surcharge/discount percentage; never negative.
 * @param isSurcharge {@code true} to add {@code percentage} to the total, {@code false} to subtract it.
 */
public record BranchPaymentMethodUpdateRequest(

        @NotNull(message = "percentage is required")
        @DecimalMin(value = "0.0", message = "percentage must not be negative")
        BigDecimal percentage,

        @NotNull(message = "isSurcharge is required")
        Boolean isSurcharge
) {
}
