package com.storeflow.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload to update an Employee's editable profile fields. Login
 * credentials (email, password) are changed through their own dedicated
 * endpoints, not through this one.
 *
 * @param fullName        full name of the employee.
 * @param telephoneNumber contact phone number.
 */
public record EmployeeUpdateRequest(

        @NotBlank(message = "fullName is required")
        String fullName,

        @NotBlank(message = "telephoneNumber is required")
        String telephoneNumber
) {
}
