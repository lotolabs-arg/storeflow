package com.storeflow.dto;

import com.storeflow.model.PaymentType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Read-only representation of a {@link com.storeflow.model.BranchPaymentMethod}.
 *
 * @param id           row identifier.
 * @param branchId     Branch this configuration belongs to.
 * @param paymentType  the payment method this configuration applies to.
 * @param percentage   surcharge/discount percentage.
 * @param isSurcharge  {@code true} = surcharge (added), {@code false} = discount (subtracted).
 * @param active       whether this configuration is currently applied at checkout.
 * @param createdAt    timestamp this row was seeded.
 */
public record BranchPaymentMethodResponse(
        UUID id,
        UUID branchId,
        PaymentType paymentType,
        BigDecimal percentage,
        Boolean isSurcharge,
        Boolean active,
        Instant createdAt
) {
}
