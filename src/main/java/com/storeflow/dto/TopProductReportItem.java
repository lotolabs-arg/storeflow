package com.storeflow.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A single Product's ranking entry in the "producto más vendido" report,
 * ranked by units sold — not revenue. Ordered by {@code totalQuantitySold}
 * descending; only {@code COMPLETED} Sales are counted.
 *
 * @param productId         the Product identifier.
 * @param productName       display name of the Product.
 * @param totalQuantitySold sum of {@code SaleItem.quantity} sold for this Product in the range.
 */
public record TopProductReportItem(
        UUID productId,
        String productName,
        BigDecimal totalQuantitySold
) {
}
