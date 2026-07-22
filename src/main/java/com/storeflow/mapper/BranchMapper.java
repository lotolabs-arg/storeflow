package com.storeflow.mapper;

import com.storeflow.dto.BranchRequest;
import com.storeflow.dto.BranchResponse;
import com.storeflow.model.Branch;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

/**
 * MapStruct mapper between {@link Branch} and its request/response DTOs.
 */
@Mapper(componentModel = "spring")
public interface BranchMapper {

    /**
     * Builds a new {@link Branch} from a creation/update request. Fields not present
     * on the request ({@code id}, {@code status}, {@code createdAt}, {@code version})
     * are left to their entity defaults.
     *
     * @param request the incoming request payload
     * @return a new, not-yet-persisted {@link Branch}
     */
    Branch toEntity(BranchRequest request);

    /**
     * Converts a persisted {@link Branch} into its read-only API representation.
     *
     * @param branch the entity to convert
     * @return the corresponding {@link BranchResponse}
     */
    BranchResponse toResponse(Branch branch);

    /**
     * Copies non-null fields from {@code request} onto an existing {@code branch},
     * leaving fields absent from the request untouched.
     *
     * @param request the incoming update payload
     * @param branch  the managed entity to update in place
     */
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void updateEntityFromRequest(BranchRequest request, @MappingTarget Branch branch);
}
