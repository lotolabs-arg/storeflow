package com.storeflow.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Read-only representation of a {@link com.storeflow.model.Employee}. Never
 * includes the password hash.
 *
 * @param id              Employee identifier.
 * @param branchId        Branch this Employee belongs to.
 * @param fullName        full name of the employee.
 * @param CUIL            CUIL of the employee.
 * @param email           login email.
 * @param telephoneNumber contact phone number.
 * @param active          whether this Employee can currently log in.
 * @param createdAt       timestamp the Employee was created.
 */
public record EmployeeResponse(
        UUID id,
        UUID branchId,
        String fullName,
        String CUIL,
        String email,
        String telephoneNumber,
        Boolean active,
        Instant createdAt
) {
}
