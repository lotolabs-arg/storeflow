package com.storeflow.mapper;

import com.storeflow.dto.OwnerCreateRequest;
import com.storeflow.dto.OwnerResponse;
import com.storeflow.model.Owner;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

/**
 * MapStruct mapper between {@link Owner} and its request/response DTOs.
 * <p>
 * The password field is copied verbatim by {@link #toEntity(OwnerCreateRequest)}
 * — hashing it with the configured {@code PasswordEncoder} is the caller
 * service's responsibility, applied after that method returns.
 */
@Mapper(componentModel = "spring")
public interface OwnerMapper {

    /**
     * Builds a new {@link Owner} from its creation request. {@code id},
     * {@code branchId}, {@code active} and {@code createdAt} are left to the
     * caller and entity defaults.
     *
     * @param request the incoming request payload
     * @return a new, not-yet-persisted {@link Owner}
     */
    Owner toEntity(OwnerCreateRequest request);

    /**
     * Converts a persisted {@link Owner} into its read-only API representation.
     *
     * @param owner the entity to convert
     * @return the corresponding {@link OwnerResponse}
     */
    OwnerResponse toResponse(Owner owner);

    /**
     * Copies profile fields (fullName, email, telephoneNumber) from a Branch
     * update request onto an existing Owner, deliberately leaving the password
     * untouched — password changes only ever go through the dedicated
     * change/reset endpoints.
     *
     * @param request the incoming Branch update payload's nested owner data
     * @param owner   the managed entity to update in place
     */
    @Mapping(target = "password", ignore = true)
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void updateProfileFromRequest(OwnerCreateRequest request, @MappingTarget Owner owner);
}
