package com.storeflow.dto;

import com.storeflow.model.UnitType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Request payload to create a {@link com.storeflow.model.Product} under a Branch,
 * including its initial stock.
 * <p>
 * {@code salePrice} is intentionally not part of this payload — it is always
 * derived server-side from {@code cost} and {@code profitMarginPercentage}.
 *
 * @param categoryId             the Category to group this Product under; must belong to the same Branch and be active.
 * @param barcode                optional barcode; unique within the Branch when present.
 * @param name                   display name of the product.
 * @param cost                   cost of this initial stock.
 * @param profitMarginPercentage profit margin percentage applied over {@code cost}.
 * @param inStock                initial stock quantity.
 * @param fractionable           whether this product can be sold in fractional quantities.
 * @param unitType               unit of measure this product is sold in.
 * @param minimumStock           optional low-stock threshold; {@code null} defaults to {@code 0} (never flagged).
 */
public record ProductCreateRequest(

        @NotNull(message = "categoryId is required")
        UUID categoryId,

        String barcode,

        @NotBlank(message = "name is required")
        String name,

        @NotNull(message = "cost is required")
        @DecimalMin(value = "0.0", message = "cost must not be negative")
        BigDecimal cost,

        @NotNull(message = "profitMarginPercentage is required")
        @DecimalMin(value = "0.0", message = "profitMarginPercentage must not be negative")
        BigDecimal profitMarginPercentage,

        @NotNull(message = "inStock is required")
        @DecimalMin(value = "0.0", message = "inStock must not be negative")
        BigDecimal inStock,

        @NotNull(message = "fractionable is required")
        Boolean fractionable,

        @NotNull(message = "unitType is required")
        UnitType unitType,

        @DecimalMin(value = "0.0", message = "minimumStock must not be negative")
        BigDecimal minimumStock
) {
}
