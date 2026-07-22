package com.storeflow.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload to create an {@link com.storeflow.model.Employee} under a Branch.
 *
 * @param fullName        full name of the employee.
 * @param CUIL            CUIL of the employee; informational only.
 * @param email           login email; unique among Employees.
 * @param password        plaintext password, hashed before persisting.
 * @param telephoneNumber contact phone number.
 */
public record EmployeeCreateRequest(

        @NotBlank(message = "fullName is required")
        String fullName,

        @NotBlank(message = "CUIL is required")
        String CUIL,

        @NotBlank(message = "email is required")
        @Email(message = "email must be a valid address")
        String email,

        @NotBlank(message = "password is required")
        @Size(min = 8, message = "password must be at least 8 characters")
        String password,

        @NotBlank(message = "telephoneNumber is required")
        String telephoneNumber
) {
}
