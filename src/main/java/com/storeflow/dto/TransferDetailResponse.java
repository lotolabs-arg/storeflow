package com.storeflow.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A single {@code TRANSFER} payment made on the report's day, listed
 * individually (rather than only summed) so the amount and
 * {@code referenceName} can be cross-checked against a home banking
 * statement.
 *
 * @param saleId        the Sale this transfer belongs to.
 * @param amount        amount transferred.
 * @param referenceName name on the receipt/voucher, if any.
 */
public record TransferDetailResponse(
        UUID saleId,
        BigDecimal amount,
        String referenceName
) {
}
