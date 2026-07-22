package com.storeflow.dto;

import java.util.UUID;

/**
 * Read-only representation of a {@link com.storeflow.model.Owner}. Never includes
 * the password hash.
 *
 * @param id              Owner identifier.
 * @param fullName        full name of the branch's principal user.
 * @param email           login email.
 * @param telephoneNumber contact phone number.
 * @param active          whether this Owner can currently log in.
 */
public record OwnerResponse(
        UUID id,
        String fullName,
        String email,
        String telephoneNumber,
        Boolean active
) {
}
