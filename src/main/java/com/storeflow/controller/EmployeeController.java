package com.storeflow.controller;

import com.storeflow.dto.EmployeeActiveUpdateRequest;
import com.storeflow.dto.EmployeeCreateRequest;
import com.storeflow.dto.EmployeePasswordChangeRequest;
import com.storeflow.dto.EmployeePasswordResetRequest;
import com.storeflow.dto.EmployeeResponse;
import com.storeflow.dto.EmployeeUpdateRequest;
import com.storeflow.mapper.EmployeeMapper;
import com.storeflow.model.Employee;
import com.storeflow.service.EmployeeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * REST endpoints for {@link Employee} management: creation under a Branch,
 * lookup, profile edits, enabling/disabling, and password management.
 * <p>
 * Endpoints scoped by {@code branchId} in the URL enforce ownership directly
 * via {@code @PreAuthorize}. Endpoints scoped only by the Employee's own
 * {@code id} (no branchId in the path) additionally rely on a service-layer
 * ownership check, since the Employee's branch is only known once it is
 * loaded from the database.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;
    private final EmployeeMapper employeeMapper;

    /**
     * Creates a new Employee under a Branch. SUPER_ADMIN, or the Owner of that
     * same branch.
     *
     * @param branchId the Branch to create the Employee under
     * @param request  the Employee data to create
     * @return {@code 201 Created} with the persisted Employee
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or (hasRole('OWNER') and #branchId == authentication.principal.branchId())")
    @PostMapping("/api/branches/{branchId}/employees")
    public ResponseEntity<EmployeeResponse> create(@PathVariable UUID branchId, @Valid @RequestBody EmployeeCreateRequest request) {
        log.info("[INFO] [START] POST /api/branches/{}/employees - email={}", branchId, request.email());
        Employee employee = employeeService.create(branchId, request);
        log.info("[INFO] [END] POST /api/branches/{}/employees - id={}", branchId, employee.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(employeeMapper.toResponse(employee));
    }

    /**
     * Lists every Employee belonging to a Branch. SUPER_ADMIN, or the Owner of
     * that same branch.
     *
     * @param branchId the Branch id to filter by
     * @return {@code 200 OK} with the matching Employees
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or (hasRole('OWNER') and #branchId == authentication.principal.branchId())")
    @GetMapping("/api/branches/{branchId}/employees")
    public ResponseEntity<List<EmployeeResponse>> getByBranchId(@PathVariable UUID branchId) {
        log.info("[INFO] [START] GET /api/branches/{}/employees", branchId);
        List<EmployeeResponse> employees = employeeService.getByBranchId(branchId).stream()
                .map(employeeMapper::toResponse)
                .toList();
        log.info("[INFO] [END] GET /api/branches/{}/employees - count={}", branchId, employees.size());
        return ResponseEntity.ok(employees);
    }

    /**
     * Fetches a single Employee by id. SUPER_ADMIN, the Owner of that
     * Employee's branch, or the Employee viewing their own record — the exact
     * branch/self match is verified inside {@code EmployeeService}, since it
     * requires the loaded entity.
     *
     * @param id the Employee id
     * @return {@code 200 OK} with the matching Employee
     */
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OWNER', 'EMPLOYEE')")
    @GetMapping("/api/employees/{id}")
    public ResponseEntity<EmployeeResponse> getById(@PathVariable UUID id) {
        log.info("[INFO] [START] GET /api/employees/{}", id);
        Employee employee = employeeService.getById(id);
        log.info("[INFO] [END] GET /api/employees/{} - active={}", id, employee.getActive());
        return ResponseEntity.ok(employeeMapper.toResponse(employee));
    }

    /**
     * Updates an Employee's editable profile fields. SUPER_ADMIN, or the Owner
     * of that Employee's branch — verified inside {@code EmployeeService}.
     *
     * @param id      the Employee id to update
     * @param request the new field values
     * @return {@code 200 OK} with the updated Employee
     */
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OWNER')")
    @PatchMapping("/api/employees/{id}")
    public ResponseEntity<EmployeeResponse> update(@PathVariable UUID id, @Valid @RequestBody EmployeeUpdateRequest request) {
        log.info("[INFO] [START] PATCH /api/employees/{}", id);
        Employee employee = employeeService.update(id, request);
        log.info("[INFO] [END] PATCH /api/employees/{}", id);
        return ResponseEntity.ok(employeeMapper.toResponse(employee));
    }

    /**
     * Enables or disables an Employee's ability to log in. SUPER_ADMIN, or the
     * Owner of that Employee's branch — verified inside {@code EmployeeService}.
     *
     * @param id      the Employee id to update
     * @param request the new active flag value
     * @return {@code 200 OK} with the updated Employee
     */
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OWNER')")
    @PatchMapping("/api/employees/{id}/active")
    public ResponseEntity<EmployeeResponse> updateActive(@PathVariable UUID id, @Valid @RequestBody EmployeeActiveUpdateRequest request) {
        log.info("[INFO] [START] PATCH /api/employees/{}/active - requestedActive={}", id, request.active());
        Employee employee = employeeService.updateActive(id, request);
        log.info("[INFO] [END] PATCH /api/employees/{}/active - newActive={}", id, employee.getActive());
        return ResponseEntity.ok(employeeMapper.toResponse(employee));
    }

    /**
     * Applies a self-service password change after verifying the current
     * password. Only the Employee acting on their own account may call this.
     *
     * @param id      the Employee id to update
     * @param request the old and new passwords
     * @return {@code 204 No Content}
     */
    @PreAuthorize("hasRole('EMPLOYEE') and #id == authentication.principal.accountId()")
    @PatchMapping("/api/employees/{id}/password")
    public ResponseEntity<Void> changePassword(@PathVariable UUID id, @Valid @RequestBody EmployeePasswordChangeRequest request) {
        log.info("[INFO] [START] PATCH /api/employees/{}/password", id);
        employeeService.changePassword(id, request);
        log.info("[INFO] [END] PATCH /api/employees/{}/password", id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Applies an admin-driven password reset, without requiring the previous
     * password. SUPER_ADMIN, or the Owner of that Employee's branch — verified
     * inside {@code EmployeeService}.
     *
     * @param id      the Employee id to update
     * @param request the new password to set
     * @return {@code 204 No Content}
     */
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OWNER')")
    @PostMapping("/api/employees/{id}/password/reset")
    public ResponseEntity<Void> resetPassword(@PathVariable UUID id, @Valid @RequestBody EmployeePasswordResetRequest request) {
        log.info("[INFO] [START] POST /api/employees/{}/password/reset", id);
        employeeService.resetPassword(id, request);
        log.info("[INFO] [END] POST /api/employees/{}/password/reset", id);
        return ResponseEntity.noContent().build();
    }
}
