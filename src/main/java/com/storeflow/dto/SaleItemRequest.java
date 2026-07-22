package com.storeflow.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A single line item requested as part of creating a {@link com.storeflow.model.Sale}.
 *
 * @param productId the Product being sold; must belong to the same Branch and be active.
 * @param quantity  quantity sold; must be a whole number unless the Product is fractionable.
 */
public record SaleItemRequest(

        @NotNull(message = "productId is required")
        UUID productId,

        @NotNull(message = "quantity is required")
        @DecimalMin(value = "0.0", inclusive = false, message = "quantity must be positive")
        BigDecimal quantity
) {
}
