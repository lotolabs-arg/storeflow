package com.storeflow.repository;

import com.storeflow.model.Employee;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence gateway for {@link Employee}.
 */
public interface EmployeeRepository extends JpaRepository<Employee, UUID> {

    /**
     * Finds every Employee belonging to a Branch.
     *
     * @param branchId the branch id to search by
     * @return the matching Employees, possibly empty
     */
    List<Employee> findByBranchId(UUID branchId);

    /**
     * Finds the Employee logging in with the given email, if any.
     *
     * @param email the login email to search by
     * @return the matching Employee, if present
     */
    Optional<Employee> findByEmail(String email);

    /**
     * Checks whether an Employee already uses the given email.
     *
     * @param email the login email to check
     * @return {@code true} if an Employee already exists with that email
     */
    boolean existsByEmail(String email);
}
