package com.storeflow.dto;

import com.storeflow.model.PaymentType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Read-only representation of a {@link com.storeflow.model.ClientAccountPayment},
 * together with the Client's resulting balance — so the caller can print a
 * receipt/comprobante without a second lookup.
 *
 * @param id                    the payment's id.
 * @param clientId              the Client who paid.
 * @param clientName            the Client's display name, for the receipt.
 * @param amount                the amount paid.
 * @param paymentType           the {@link com.storeflow.model.PaymentType} the money was collected through.
 * @param referenceName         optional free-text reference.
 * @param remainingAccountAmount the Client's {@code currentAccountAmount} right after this payment.
 * @param paidBy                who recorded this payment.
 * @param paidAt                timestamp this payment was recorded.
 */
public record ClientAccountPaymentResponse(
        UUID id,
        UUID clientId,
        String clientName,
        BigDecimal amount,
        PaymentType paymentType,
        String referenceName,
        BigDecimal remainingAccountAmount,
        UUID paidBy,
        Instant paidAt
) {
}
