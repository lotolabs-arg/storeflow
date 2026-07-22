package com.storeflow.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A single Client's ranking entry in the "cliente que más compró" report,
 * ranked by total amount spent. Ordered by {@code totalAmountSpent}
 * descending; only {@code COMPLETED}, non-anonymous Sales are counted.
 *
 * @param clientId         the Client identifier.
 * @param clientName       {@code fullName} if set, otherwise {@code whatsappNumber}.
 * @param totalAmountSpent sum of {@code Sale.amount} for this Client in the range.
 */
public record TopClientReportItem(
        UUID clientId,
        String clientName,
        BigDecimal totalAmountSpent
) {
}
