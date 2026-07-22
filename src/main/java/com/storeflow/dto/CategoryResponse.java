package com.storeflow.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Read-only representation of a {@link com.storeflow.model.Category}.
 *
 * @param id        Category identifier.
 * @param branchId  Branch this Category belongs to.
 * @param name      display name of the category.
 * @param active    whether this Category can still be assigned to Products.
 * @param isDefault whether this is the Branch's permanent "Sin etiqueta"
 *                  fallback Category — it can never be renamed or disabled.
 * @param createdAt timestamp the Category was created.
 */
public record CategoryResponse(
        UUID id,
        UUID branchId,
        String name,
        Boolean active,
        Boolean isDefault,
        Instant createdAt
) {
}
