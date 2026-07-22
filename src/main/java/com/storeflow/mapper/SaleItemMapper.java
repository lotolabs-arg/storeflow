package com.storeflow.mapper;

import com.storeflow.dto.SaleItemResponse;
import com.storeflow.model.Product;
import com.storeflow.model.SaleItem;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * MapStruct mapper composing a {@link SaleItem} together with its
 * {@link Product}'s name into a {@link SaleItemResponse}.
 * <p>
 * Both entities have an {@code id} property, so the target {@code id} is
 * explicitly qualified to {@code saleItem} to avoid ambiguity.
 */
@Mapper(componentModel = "spring")
public interface SaleItemMapper {

    /**
     * Composes the read-only API representation of a {@link SaleItem}
     * together with its {@link Product}'s name.
     *
     * @param saleItem the entity to convert
     * @param product  the sold Product, used only for its {@code name}
     * @return the corresponding {@link SaleItemResponse}
     */
    @Mapping(target = "id", source = "saleItem.id")
    @Mapping(target = "productName", source = "product.name")
    SaleItemResponse toResponse(SaleItem saleItem, Product product);
}
