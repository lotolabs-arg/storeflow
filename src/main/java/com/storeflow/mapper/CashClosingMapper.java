package com.storeflow.mapper;

import com.storeflow.dto.CashClosingResponse;
import com.storeflow.model.CashClosing;
import org.mapstruct.Mapper;

/**
 * MapStruct mapper between {@link CashClosing} and its response DTO.
 */
@Mapper(componentModel = "spring")
public interface CashClosingMapper {

    /**
     * Converts a persisted {@link CashClosing} into its read-only API representation.
     *
     * @param cashClosing the entity to convert
     * @return the corresponding {@link CashClosingResponse}
     */
    CashClosingResponse toResponse(CashClosing cashClosing);
}
