package com.storeflow.dto;

import com.storeflow.model.UnitType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Request payload for the single Product edit screen: covers every editable
 * field at once — catalog data, cost/margin, and current stock — so the
 * front end can show one form, pre-filled from {@link ProductResponse}, and
 * submit it as-is (unchanged fields simply come back with their same value).
 * <p>
 * {@code inStock} here is the Product's new total stock, not an incoming
 * quantity to add — the client is responsible for showing the current value
 * and letting the user overwrite it directly.
 *
 * @param categoryId             the Category to group this Product under; must belong to the same Branch and be active.
 * @param barcode                optional barcode; unique within the Branch when present.
 * @param name                   display name of the product.
 * @param cost                   current cost of the product.
 * @param profitMarginPercentage profit margin percentage applied over {@code cost}.
 * @param inStock                the product's new total stock (overwrites the previous value; not additive).
 * @param fractionable           whether this product can be sold in fractional quantities.
 * @param unitType               unit of measure this product is sold in.
 * @param minimumStock           low-stock threshold; {@code null} defaults to {@code 0} (never flagged).
 */
public record ProductUpdateRequest(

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
