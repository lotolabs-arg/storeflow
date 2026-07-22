package com.storeflow.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Aggregated sales for a single Category within a date range, part of the
 * "ventas por categoría" report. Ordered by {@code totalRevenue} descending;
 * only {@code COMPLETED} Sales are counted.
 *
 * @param categoryId    the Category identifier.
 * @param categoryName  display name of the Category.
 * @param totalQuantity sum of {@code SaleItem.quantity} sold under this Category in the range.
 * @param totalRevenue  sum of {@code SaleItem.subtotal} sold under this Category in the range.
 */
public record CategorySalesReportItem(
        UUID categoryId,
        String categoryName,
        BigDecimal totalQuantity,
        BigDecimal totalRevenue
) {
}
