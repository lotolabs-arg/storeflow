package com.storeflow.mapper;

import com.storeflow.dto.CategoryCreateRequest;
import com.storeflow.dto.CategoryResponse;
import com.storeflow.dto.CategoryUpdateRequest;
import com.storeflow.model.Category;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

/**
 * MapStruct mapper between {@link Category} and its request/response DTOs.
 */
@Mapper(componentModel = "spring")
public interface CategoryMapper {

    /**
     * Builds a new {@link Category} from its creation request. {@code id},
     * {@code branchId}, {@code active} and {@code createdAt} are left to the
     * caller and entity defaults.
     *
     * @param request the incoming request payload
     * @return a new, not-yet-persisted {@link Category}
     */
    Category toEntity(CategoryCreateRequest request);

    /**
     * Converts a persisted {@link Category} into its read-only API representation.
     *
     * @param category the entity to convert
     * @return the corresponding {@link CategoryResponse}
     */
    CategoryResponse toResponse(Category category);

    /**
     * Copies non-null fields from {@code request} onto an existing
     * {@code category}, leaving fields absent from the request untouched.
     *
     * @param request  the incoming update payload
     * @param category the managed entity to update in place
     */
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void updateEntityFromRequest(CategoryUpdateRequest request, @MappingTarget Category category);
}
