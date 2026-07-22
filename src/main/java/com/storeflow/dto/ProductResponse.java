package com.storeflow.dto;

import com.storeflow.model.UnitType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Read-only representation of a {@link com.storeflow.model.Product}, including
 * its Category's name for display without a second client-side lookup.
 *
 * @param id                     Product identifier.
 * @param branchId               Branch this Product belongs to.
 * @param categoryId             Category this Product is grouped under.
 * @param categoryName           display name of {@code categoryId}, resolved server-side.
 * @param barcode                barcode, if any.
 * @param name                   display name of the product.
 * @param cost                   cost of the last restock.
 * @param profitMarginPercentage profit margin percentage applied over {@code cost}.
 * @param salePrice              sale price, derived from {@code cost} and {@code profitMarginPercentage}.
 * @param inStock                current stock quantity.
 * @param fractionable           whether this product can be sold in fractional quantities.
 * @param unitType               unit of measure this product is sold in.
 * @param active                 whether this Product can currently be sold.
 * @param createdAt              timestamp the Product was created.
 * @param version                optimistic lock version.
 * @param minimumStock           low-stock threshold; {@code 0} means never flagged.
 */
public record ProductResponse(
        UUID id,
        UUID branchId,
        UUID categoryId,
        String categoryName,
        String barcode,
        String name,
        BigDecimal cost,
        BigDecimal profitMarginPercentage,
        BigDecimal salePrice,
        BigDecimal inStock,
        Boolean fractionable,
        UnitType unitType,
        Boolean active,
        Instant createdAt,
        Long version,
        BigDecimal minimumStock
) {
}
