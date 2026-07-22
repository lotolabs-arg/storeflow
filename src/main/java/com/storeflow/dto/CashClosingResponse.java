package com.storeflow.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Read-only representation of a {@link com.storeflow.model.CashClosing}.
 *
 * @param closingDate        the calendar day this closing covers.
 * @param countedCashAmount  physical cash amount counted.
 * @param expectedCashAmount net {@code CASH} total computed from that day's Sales at the moment of closing.
 * @param difference         {@code countedCashAmount - expectedCashAmount}.
 * @param notes              free-text note, if any.
 * @param closedBy           who recorded this closing; {@code null} if a SUPER_ADMIN did.
 * @param closedAt           timestamp this closing was last recorded.
 */
public record CashClosingResponse(
        LocalDate closingDate,
        BigDecimal countedCashAmount,
        BigDecimal expectedCashAmount,
        BigDecimal difference,
        String notes,
        UUID closedBy,
        Instant closedAt
) {
}
