package com.storeflow.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A single payment portion requested as part of creating a
 * {@link com.storeflow.model.Sale}.
 * <p>
 * {@code baseAmount} is the slice of the sale's total-to-cover (product
 * subtotal plus the sale's own {@code adjustmentAmount}, if any) allocated to
 * this payment method — every request's {@code baseAmount} must sum exactly
 * to that total. The method's own surcharge/discount percentage is applied
 * automatically by the server on top of it.
 *
 * @param branchPaymentMethodId the payment method configuration to pay through; must belong to the same Branch and be active.
 * @param baseAmount            the pre-fee portion allocated to this method.
 * @param referenceName         optional name on the receipt/voucher, used for {@code TRANSFER}.
 */
public record SalePaymentMethodRequest(

        @NotNull(message = "branchPaymentMethodId is required")
        UUID branchPaymentMethodId,

        @NotNull(message = "baseAmount is required")
        @DecimalMin(value = "0.0", inclusive = false, message = "baseAmount must be positive")
        BigDecimal baseAmount,

        String referenceName
) {
}
