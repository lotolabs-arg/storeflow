package com.storeflow.mapper;

import com.storeflow.dto.ProductCreateRequest;
import com.storeflow.dto.ProductResponse;
import com.storeflow.dto.ProductUpdateRequest;
import com.storeflow.model.Category;
import com.storeflow.model.Product;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

/**
 * MapStruct mapper between {@link Product} and its request/response DTOs.
 * <p>
 * {@code salePrice} is never mapped from a request — it is always computed by
 * {@code ProductService} from {@code cost} and {@code profitMarginPercentage}.
 */
@Mapper(componentModel = "spring")
public interface ProductMapper {

    /**
     * Builds a new {@link Product} from its creation request. {@code id},
     * {@code branchId}, {@code salePrice}, {@code active}, {@code createdAt}
     * and {@code version} are left to the caller, the service layer, and
     * entity defaults.
     *
     * @param request the incoming request payload
     * @return a new, not-yet-persisted {@link Product}
     */
    Product toEntity(ProductCreateRequest request);

    /**
     * Composes the read-only API representation of a {@link Product} together
     * with its {@link Category}'s name, so clients don't need a second lookup.
     * <p>
     * {@code Product} and {@code Category} share several field names ({@code id},
     * {@code branchId}, {@code name}, {@code active}, {@code createdAt}), so every
     * target property is explicitly qualified to the intended source parameter to
     * avoid ambiguity.
     *
     * @param product  the entity to convert
     * @param category the Product's Category, used only for its {@code name}
     * @return the corresponding {@link ProductResponse}
     */
    @Mapping(target = "id", source = "product.id")
    @Mapping(target = "branchId", source = "product.branchId")
    @Mapping(target = "name", source = "product.name")
    @Mapping(target = "active", source = "product.active")
    @Mapping(target = "createdAt", source = "product.createdAt")
    @Mapping(target = "categoryName", source = "category.name")
    ProductResponse toResponse(Product product, Category category);

    /**
     * Copies every field from {@code request} onto an existing {@code product}
     * — catalog data, cost, margin and stock all together, since the edit
     * screen is a single form covering the whole Product. {@code salePrice}
     * is intentionally not mapped here: {@code ProductService} recomputes it
     * from the (possibly just-updated) {@code cost}/{@code profitMarginPercentage}
     * after this call.
     *
     * @param request the incoming update payload
     * @param product the managed entity to update in place
     */
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void updateEntityFromRequest(ProductUpdateRequest request, @MappingTarget Product product);
}
