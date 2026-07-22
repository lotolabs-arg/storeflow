package com.storeflow.mapper;

import com.storeflow.dto.ClientFindOrCreateRequest;
import com.storeflow.dto.ClientResponse;
import com.storeflow.dto.ClientUpdateRequest;
import com.storeflow.model.Client;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;

/**
 * MapStruct mapper between {@link Client} and its request/response DTOs.
 * <p>
 * Unlike other update mappers in this system, {@link #updateEntityFromRequest}
 * does NOT ignore null properties — {@code currentAccountLimit} being
 * {@code null} is a meaningful value (no limit), not "leave unchanged", so
 * every field in {@link ClientUpdateRequest} is always applied in full.
 */
@Mapper(componentModel = "spring")
public interface ClientMapper {

    /**
     * Builds a new {@link Client} from its lazy-creation request. {@code id},
     * {@code branchId}, {@code clientDNI}, {@code currentAccountAmount},
     * {@code currentAccountLimit}, {@code hasCurrentAccount} and
     * {@code createdAt} are left to the caller and entity defaults.
     *
     * @param request the incoming request payload
     * @return a new, not-yet-persisted {@link Client}
     */
    Client toEntity(ClientFindOrCreateRequest request);

    /**
     * Converts a persisted {@link Client} into its read-only API representation.
     *
     * @param client the entity to convert
     * @return the corresponding {@link ClientResponse}
     */
    ClientResponse toResponse(Client client);

    /**
     * Copies every field from {@code request} onto an existing {@code client},
     * including nulls — {@code currentAccountLimit} being absent from the
     * request means "no limit", so it must actually overwrite the entity's
     * current value rather than being skipped.
     *
     * @param request the incoming update payload
     * @param client  the managed entity to update in place
     */
    void updateEntityFromRequest(ClientUpdateRequest request, @MappingTarget Client client);
}
