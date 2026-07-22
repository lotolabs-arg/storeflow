package com.storeflow.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Request payload to create a {@link com.storeflow.model.Sale}.
 * <p>
 * {@code sellerType}/{@code sellerId} are never part of this payload — they
 * are always resolved from the authenticated principal. {@code amount} is
 * never accepted either; it is always computed server-side from
 * {@code items}, {@code adjustmentAmount} and {@code payments}.
 * <p>
 * {@code adjustmentAmount} and {@code adjustmentDescription} must both be
 * present together, or both be absent — enforced by {@code SaleService}, not
 * by field-level validation.
 *
 * @param clientId              the Client billed for this sale; {@code null} means anonymous. Required if any payment uses {@code CURRENT_ACCOUNT}.
 * @param items                 the line items sold; must not be empty.
 * @param adjustmentAmount      manual, ad-hoc fixed correction for this sale (positive or negative); {@code null} means none. Added to the product subtotal before payments are split.
 * @param adjustmentDescription justification for {@code adjustmentAmount}.
 * @param payments              how the sale's total-to-cover (product subtotal plus {@code adjustmentAmount}) was split across payment methods; must not be empty, and their {@code baseAmount}s must sum to that total.
 * @param fiscallyInvoiced      whether this sale should be fiscally invoiced; defaults to {@code false} when omitted.
 */
public record SaleCreateRequest(
        UUID clientId,

        @NotEmpty(message = "items must not be empty")
        @Valid
        List<SaleItemRequest> items,

        BigDecimal adjustmentAmount,

        String adjustmentDescription,

        @NotEmpty(message = "payments must not be empty")
        @Valid
        List<SalePaymentMethodRequest> payments,

        Boolean fiscallyInvoiced
) {
}
