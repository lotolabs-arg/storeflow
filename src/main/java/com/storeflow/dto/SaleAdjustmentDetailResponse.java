package com.storeflow.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * A single Sale's manual adjustment, made on the report's day, listed
 * individually (rather than only summed) so the cashier doing the physical
 * till count can see which sales had an adjustment and why, before deciding
 * whether it explains a difference in the count.
 *
 * @param saleId                 the Sale this adjustment belongs to.
 * @param saleDate               when the sale was made.
 * @param adjustmentAmount       the adjustment amount, positive or negative.
 * @param adjustmentDescription  the seller's justification for the adjustment.
 */
public record SaleAdjustmentDetailResponse(
        UUID saleId,
        Instant saleDate,
        BigDecimal adjustmentAmount,
        String adjustmentDescription
) {
}
