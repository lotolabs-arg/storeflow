package com.storeflow.mapper;

import com.storeflow.dto.SalePaymentMethodResponse;
import com.storeflow.model.BranchPaymentMethod;
import com.storeflow.model.SalePaymentMethod;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * MapStruct mapper composing a {@link SalePaymentMethod} together with the
 * {@link BranchPaymentMethod} it was paid through into a
 * {@link SalePaymentMethodResponse}.
 * <p>
 * Both entities have an {@code id} property, so the target {@code id} is
 * explicitly qualified to {@code salePaymentMethod} to avoid ambiguity.
 */
@Mapper(componentModel = "spring")
public interface SalePaymentMethodMapper {

    /**
     * Composes the read-only API representation of a {@link SalePaymentMethod}
     * together with its {@link BranchPaymentMethod}'s payment type.
     *
     * @param salePaymentMethod   the entity to convert
     * @param branchPaymentMethod the configuration paid through, used only for its {@code paymentType}
     * @return the corresponding {@link SalePaymentMethodResponse}
     */
    @Mapping(target = "id", source = "salePaymentMethod.id")
    @Mapping(target = "paymentType", source = "branchPaymentMethod.paymentType")
    SalePaymentMethodResponse toResponse(SalePaymentMethod salePaymentMethod, BranchPaymentMethod branchPaymentMethod);
}
