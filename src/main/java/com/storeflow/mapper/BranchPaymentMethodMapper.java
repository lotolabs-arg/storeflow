package com.storeflow.mapper;

import com.storeflow.dto.BranchPaymentMethodResponse;
import com.storeflow.dto.BranchPaymentMethodUpdateRequest;
import com.storeflow.model.BranchPaymentMethod;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;

/**
 * MapStruct mapper between {@link BranchPaymentMethod} and its request/response DTOs.
 */
@Mapper(componentModel = "spring")
public interface BranchPaymentMethodMapper {

    /**
     * Converts a persisted {@link BranchPaymentMethod} into its read-only API representation.
     *
     * @param branchPaymentMethod the entity to convert
     * @return the corresponding {@link BranchPaymentMethodResponse}
     */
    BranchPaymentMethodResponse toResponse(BranchPaymentMethod branchPaymentMethod);

    /**
     * Copies the new percentage and surcharge/discount direction from
     * {@code request} onto an existing {@code branchPaymentMethod}. Both
     * fields are required by the request's own validation, so this always
     * overwrites both in full.
     *
     * @param request             the incoming update payload
     * @param branchPaymentMethod the managed entity to update in place
     */
    void updateEntityFromRequest(BranchPaymentMethodUpdateRequest request, @MappingTarget BranchPaymentMethod branchPaymentMethod);
}
