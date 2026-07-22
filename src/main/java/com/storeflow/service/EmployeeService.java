package com.storeflow.service;

import com.storeflow.dto.EmployeeActiveUpdateRequest;
import com.storeflow.dto.EmployeeCreateRequest;
import com.storeflow.dto.EmployeePasswordChangeRequest;
import com.storeflow.dto.EmployeePasswordResetRequest;
import com.storeflow.dto.EmployeeUpdateRequest;
import com.storeflow.exception.BusinessRuleViolationException;
import com.storeflow.exception.DuplicateResourceException;
import com.storeflow.exception.InvalidCredentialsException;
import com.storeflow.exception.ResourceNotFoundException;
import com.storeflow.mapper.EmployeeMapper;
import com.storeflow.model.Branch;
import com.storeflow.model.BranchStatus;
import com.storeflow.model.Employee;
import com.storeflow.repository.BranchRepository;
import com.storeflow.repository.EmployeeRepository;
import com.storeflow.security.AuthenticatedUser;
import com.storeflow.security.Role;
import com.storeflow.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Business logic for {@link Employee}: creation under a Branch, profile edits,
 * enabling/disabling, and password management.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final BranchRepository branchRepository;
    private final EmployeeMapper employeeMapper;
    private final PasswordEncoder passwordEncoder;

    /**
     * Creates a new Employee under a Branch, after verifying the Branch is
     * {@code ACTIVE} and the requested email is not already in use by another
     * Employee.
     *
     * @param branchId the Branch to create the Employee under
     * @param request  the Employee data to persist
     * @return the persisted {@link Employee}
     * @throws ResourceNotFoundException      if no Branch exists with that id
     * @throws BusinessRuleViolationException if the Branch is not {@code ACTIVE}
     * @throws DuplicateResourceException     if the email is already used by another Employee
     */
    @Transactional
    public Employee create(UUID branchId, EmployeeCreateRequest request) {
        log.info("[INFO] [START] create - branchId={}, email={}", branchId, request.email());
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] create - branch not found, branchId={}", branchId);
                    return new ResourceNotFoundException("Branch not found: " + branchId);
                });
        if (branch.getStatus() != BranchStatus.ACTIVE) {
            log.error("[ERROR] [FAIL] create - branch not ACTIVE, branchId={}, status={}", branchId, branch.getStatus());
            throw new BusinessRuleViolationException("Cannot create an employee under a branch with status " + branch.getStatus());
        }
        if (employeeRepository.existsByEmail(request.email())) {
            log.error("[ERROR] [FAIL] create - duplicate email={}", request.email());
            throw new DuplicateResourceException("An employee already exists with email=" + request.email());
        }

        Employee employee = employeeMapper.toEntity(request);
        employee.setBranchId(branchId);
        employee.setPassword(passwordEncoder.encode(request.password()));
        Employee saved = employeeRepository.save(employee);
        log.info("[INFO] [END] create - id={}, branchId={}", saved.getId(), branchId);
        return saved;
    }

    /**
     * Fetches an Employee by id, after verifying the caller is allowed to see
     * it — SUPER_ADMIN, the Owner of that Employee's branch, or the Employee
     * viewing their own record.
     *
     * @param id the Employee id to look up
     * @return the matching {@link Employee}
     * @throws ResourceNotFoundException if no Employee exists with that id
     * @throws AccessDeniedException     if the caller is not allowed to access it
     */
    @Transactional(readOnly = true)
    public Employee getById(UUID id) {
        log.info("[INFO] [START] getById - id={}", id);
        Employee employee = employeeRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] getById - employee not found, id={}", id);
                    return new ResourceNotFoundException("Employee not found: " + id);
                });
        assertCanAccess(employee);
        log.info("[INFO] [END] getById - id={}, active={}", id, employee.getActive());
        return employee;
    }

    /**
     * Fetches every Employee belonging to a Branch.
     *
     * @param branchId the Branch id to search by
     * @return the matching Employees, possibly empty
     */
    @Transactional(readOnly = true)
    public List<Employee> getByBranchId(UUID branchId) {
        log.info("[INFO] [START] getByBranchId - branchId={}", branchId);
        List<Employee> employees = employeeRepository.findByBranchId(branchId);
        log.info("[INFO] [END] getByBranchId - branchId={}, count={}", branchId, employees.size());
        return employees;
    }

    /**
     * Updates an Employee's editable profile fields (not login credentials).
     *
     * @param id      the Employee id to update
     * @param request the new field values
     * @return the updated {@link Employee}
     * @throws ResourceNotFoundException if no Employee exists with that id
     * @throws AccessDeniedException     if the caller is not allowed to update it
     */
    @Transactional
    public Employee update(UUID id, EmployeeUpdateRequest request) {
        log.info("[INFO] [START] update - id={}", id);
        Employee employee = getById(id);
        employeeMapper.updateEntityFromRequest(request, employee);
        Employee saved = employeeRepository.save(employee);
        log.info("[INFO] [END] update - id={}", id);
        return saved;
    }

    /**
     * Enables or disables an Employee's ability to log in. This is the
     * soft-delete mechanism for Employees.
     *
     * @param id      the Employee id to update
     * @param request the new active flag value
     * @return the updated {@link Employee}
     * @throws ResourceNotFoundException if no Employee exists with that id
     * @throws AccessDeniedException     if the caller is not allowed to update it
     */
    @Transactional
    public Employee updateActive(UUID id, EmployeeActiveUpdateRequest request) {
        log.info("[INFO] [START] updateActive - id={}, requestedActive={}", id, request.active());
        Employee employee = getById(id);
        Boolean previousActive = employee.getActive();
        employee.setActive(request.active());
        Employee saved = employeeRepository.save(employee);
        log.info("[INFO] [END] updateActive - id={}, previousActive={}, newActive={}", id, previousActive, saved.getActive());
        return saved;
    }

    /**
     * Applies a self-service password change after verifying the current
     * password.
     *
     * @param id      the Employee id to update
     * @param request the old and new passwords
     * @throws ResourceNotFoundException   if no Employee exists with that id
     * @throws InvalidCredentialsException if {@code oldPassword} does not match
     */
    @Transactional
    public void changePassword(UUID id, EmployeePasswordChangeRequest request) {
        log.info("[INFO] [START] changePassword - id={}", id);
        Employee employee = getById(id);
        if (!passwordEncoder.matches(request.oldPassword(), employee.getPassword())) {
            log.error("[ERROR] [FAIL] changePassword - id={}, old password mismatch", id);
            throw new InvalidCredentialsException("Current password is incorrect");
        }
        employee.setPassword(passwordEncoder.encode(request.newPassword()));
        employeeRepository.save(employee);
        log.info("[INFO] [END] changePassword - id={}", id);
    }

    /**
     * Applies an admin-driven password reset (Owner of the Employee's Branch,
     * or SUPER_ADMIN), without requiring the previous password. The new
     * password is chosen by whoever performs the reset, not generated by the
     * system.
     *
     * @param id      the Employee id to update
     * @param request the new password to set
     * @throws ResourceNotFoundException if no Employee exists with that id
     * @throws AccessDeniedException     if the caller is not allowed to reset it
     */
    @Transactional
    public void resetPassword(UUID id, EmployeePasswordResetRequest request) {
        log.info("[INFO] [START] resetPassword - id={}", id);
        Employee employee = getById(id);
        employee.setPassword(passwordEncoder.encode(request.newPassword()));
        employeeRepository.save(employee);
        log.info("[INFO] [END] resetPassword - id={}", id);
    }

    /**
     * Verifies the caller is allowed to access the given Employee: SUPER_ADMIN
     * always, an OWNER only for Employees in their own branch, and an EMPLOYEE
     * only for their own record. This check exists because a URL like
     * {@code /api/employees/{id}} carries no branch information to verify
     * against until the entity is actually loaded.
     *
     * @param employee the loaded entity to check access against
     * @throws AccessDeniedException if the caller does not satisfy any of the above
     */
    private void assertCanAccess(Employee employee) {
        AuthenticatedUser current = SecurityUtils.currentUser();
        boolean allowed = current.role() == Role.SUPER_ADMIN
                || (current.role() == Role.OWNER && employee.getBranchId().equals(current.branchId()))
                || (current.role() == Role.EMPLOYEE && employee.getId().equals(current.accountId()));
        if (!allowed) {
            log.warn("[WARN] [ACCESS_DENIED] employee id={} not accessible by role={}, callerAccountId={}",
                    employee.getId(), current.role(), current.accountId());
            throw new AccessDeniedException("Not authorized to access this employee");
        }
    }
}
