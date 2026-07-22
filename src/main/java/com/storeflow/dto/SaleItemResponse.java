package com.storeflow.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Read-only representation of a {@link com.storeflow.model.SaleItem},
 * including its Product's name so clients don't need a second lookup.
 *
 * @param id              line item identifier.
 * @param productId       the Product sold.
 * @param productName     display name of {@code productId}, resolved server-side.
 * @param quantity        quantity sold.
 * @param unitPriceAtSale snapshot of the Product's sale price at the moment of the sale.
 * @param subtotal        {@code unitPriceAtSale * quantity}, snapshot.
 */
public record SaleItemResponse(
        UUID id,
        UUID productId,
        String productName,
        BigDecimal quantity,
        BigDecimal unitPriceAtSale,
        BigDecimal subtotal
) {
}
