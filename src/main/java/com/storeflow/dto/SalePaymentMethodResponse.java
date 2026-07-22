package com.storeflow.dto;

import com.storeflow.model.PaymentType;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Read-only representation of a {@link com.storeflow.model.SalePaymentMethod},
 * including its payment type so clients don't need a second lookup. Carries
 * only where the money physically came from — no surcharge/discount math
 * lives here; see {@code SaleResponse.feeAmount} for the sale's single fee.
 *
 * @param id                    row identifier.
 * @param branchPaymentMethodId the payment method configuration paid through.
 * @param paymentType           the underlying payment method, resolved server-side.
 * @param baseAmount            the amount allocated to this method, exactly as entered by the seller.
 * @param referenceName         name on the receipt/voucher, if any.
 */
public record SalePaymentMethodResponse(
        UUID id,
        UUID branchPaymentMethodId,
        PaymentType paymentType,
        BigDecimal baseAmount,
        String referenceName
) {
}
