package com.storeflow.mapper;

import com.storeflow.dto.EmployeeCreateRequest;
import com.storeflow.dto.EmployeeResponse;
import com.storeflow.dto.EmployeeUpdateRequest;
import com.storeflow.model.Employee;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

/**
 * MapStruct mapper between {@link Employee} and its request/response DTOs.
 * <p>
 * The password field is copied verbatim by {@link #toEntity(EmployeeCreateRequest)}
 * — hashing it with the configured {@code PasswordEncoder} is the caller
 * service's responsibility, applied after this method returns.
 */
@Mapper(componentModel = "spring")
public interface EmployeeMapper {

    /**
     * Builds a new {@link Employee} from its creation request. {@code id},
     * {@code branchId}, {@code active} and {@code createdAt} are left to the
     * caller and entity defaults.
     *
     * @param request the incoming request payload
     * @return a new, not-yet-persisted {@link Employee}
     */
    Employee toEntity(EmployeeCreateRequest request);

    /**
     * Converts a persisted {@link Employee} into its read-only API representation.
     *
     * @param employee the entity to convert
     * @return the corresponding {@link EmployeeResponse}
     */
    EmployeeResponse toResponse(Employee employee);

    /**
     * Copies non-null fields from {@code request} onto an existing
     * {@code employee}, leaving fields absent from the request untouched.
     *
     * @param request  the incoming update payload
     * @param employee the managed entity to update in place
     */
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void updateEntityFromRequest(EmployeeUpdateRequest request, @MappingTarget Employee employee);
}
