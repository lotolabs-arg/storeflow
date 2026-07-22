package com.storeflow.service;

import com.storeflow.dto.AccountSummary;
import com.storeflow.dto.AuthResponse;
import com.storeflow.dto.LoginRequest;
import com.storeflow.dto.LoginSelectRequest;
import com.storeflow.exception.AccountDisabledException;
import com.storeflow.exception.BusinessRuleViolationException;
import com.storeflow.exception.InvalidCredentialsException;
import com.storeflow.model.Branch;
import com.storeflow.model.BranchStatus;
import com.storeflow.model.Employee;
import com.storeflow.model.Owner;
import com.storeflow.repository.BranchRepository;
import com.storeflow.repository.EmployeeRepository;
import com.storeflow.repository.OwnerRepository;
import com.storeflow.security.JwtService;
import com.storeflow.security.Role;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Business logic for the password-based login flow shared by Owner and
 * Employee. SUPER_ADMIN authenticates separately, through Google OAuth2 and
 * {@code OAuth2LoginSuccessHandler}.
 * <p>
 * Because Owner and Employee are separate tables each with its own unique
 * email constraint, the same email/password pair can — rarely — be valid for
 * an Owner in one Branch and an Employee in another. {@link #login} surfaces
 * that as an explicit choice rather than guessing.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final OwnerRepository ownerRepository;
    private final EmployeeRepository employeeRepository;
    private final BranchRepository branchRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    /**
     * Attempts to log in with the given email/password, checking both the
     * Owner and Employee tables.
     *
     * @param request the submitted credentials
     * @return an issued-token response if exactly one account matches, or a
     * selection-required response listing every matching candidate
     * @throws InvalidCredentialsException if no account matches
     * @throws AccountDisabledException    if the single matching account is deactivated
     */
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        log.info("[INFO] [START] login - email={}", request.email());

        Optional<Owner> ownerMatch = ownerRepository.findByEmail(request.email())
                .filter(owner -> passwordEncoder.matches(request.password(), owner.getPassword()));
        Optional<Employee> employeeMatch = employeeRepository.findByEmail(request.email())
                .filter(employee -> passwordEncoder.matches(request.password(), employee.getPassword()));

        if (ownerMatch.isPresent() && employeeMatch.isPresent()) {
            log.info("[INFO] [END] login - email={}, result=COLLISION", request.email());
            return AuthResponse.selectionRequired(buildCandidates(ownerMatch.get(), employeeMatch.get()));
        }
        if (ownerMatch.isPresent()) {
            AuthResponse response = issueForOwner(ownerMatch.get());
            log.info("[INFO] [END] login - email={}, result=OWNER, accountId={}", request.email(), ownerMatch.get().getId());
            return response;
        }
        if (employeeMatch.isPresent()) {
            AuthResponse response = issueForEmployee(employeeMatch.get());
            log.info("[INFO] [END] login - email={}, result=EMPLOYEE, accountId={}", request.email(), employeeMatch.get().getId());
            return response;
        }

        log.warn("[WARN] [INVALID_CREDENTIALS] login - email={}, no account matched", request.email());
        throw new InvalidCredentialsException("Invalid email or password");
    }

    /**
     * Confirms which account to use after {@link #login} returned a
     * selection-required response, re-validating credentials from scratch
     * rather than trusting {@code accountId} alone.
     *
     * @param request the credentials plus the chosen account id
     * @return the issued-token response for the chosen account
     * @throws InvalidCredentialsException if the credentials no longer match, or
     *                                     {@code accountId} does not correspond to either match
     * @throws AccountDisabledException    if the chosen account is deactivated
     */
    @Transactional(readOnly = true)
    public AuthResponse loginSelect(LoginSelectRequest request) {
        log.info("[INFO] [START] loginSelect - email={}, accountId={}", request.email(), request.accountId());

        Optional<Owner> ownerMatch = ownerRepository.findByEmail(request.email())
                .filter(owner -> owner.getId().equals(request.accountId()))
                .filter(owner -> passwordEncoder.matches(request.password(), owner.getPassword()));
        if (ownerMatch.isPresent()) {
            AuthResponse response = issueForOwner(ownerMatch.get());
            log.info("[INFO] [END] loginSelect - email={}, result=OWNER, accountId={}", request.email(), request.accountId());
            return response;
        }

        Optional<Employee> employeeMatch = employeeRepository.findByEmail(request.email())
                .filter(employee -> employee.getId().equals(request.accountId()))
                .filter(employee -> passwordEncoder.matches(request.password(), employee.getPassword()));
        if (employeeMatch.isPresent()) {
            AuthResponse response = issueForEmployee(employeeMatch.get());
            log.info("[INFO] [END] loginSelect - email={}, result=EMPLOYEE, accountId={}", request.email(), request.accountId());
            return response;
        }

        log.warn("[WARN] [INVALID_CREDENTIALS] loginSelect - email={}, accountId={}, no account matched", request.email(), request.accountId());
        throw new InvalidCredentialsException("Invalid email, password, or account selection");
    }

    /**
     * Builds the candidate list offered when both an Owner and an Employee
     * match the same credentials.
     *
     * @param owner    the matching Owner
     * @param employee the matching Employee
     * @return the two candidates, each carrying their Branch's display name
     */
    private List<AccountSummary> buildCandidates(Owner owner, Employee employee) {
        List<AccountSummary> candidates = new ArrayList<>();
        candidates.add(new AccountSummary(owner.getId(), Role.OWNER.name(), owner.getBranchId(), branchName(owner.getBranchId())));
        candidates.add(new AccountSummary(employee.getId(), Role.EMPLOYEE.name(), employee.getBranchId(), branchName(employee.getBranchId())));
        return candidates;
    }

    /**
     * Issues a token for a matched Owner, after checking it is still active.
     * Unlike {@link #issueForEmployee}, a non-{@code ACTIVE} Branch does NOT
     * block an Owner's login — the Owner can still log in to consult data
     * (reports, debts, etc.); the frontend shows a persistent warning banner
     * and blocks operational actions (selling, etc.) using {@code branchStatus}.
     *
     * @param owner the matched Owner
     * @return the issued-token response
     * @throws AccountDisabledException if the Owner is deactivated
     */
    private AuthResponse issueForOwner(Owner owner) {
        if (!Boolean.TRUE.equals(owner.getActive())) {
            log.warn("[WARN] [ACCOUNT_DISABLED] issueForOwner - id={}", owner.getId());
            throw new AccountDisabledException("This account has been disabled");
        }
        Branch branch = loadBranch(owner.getBranchId());
        JwtService.IssuedToken issued = jwtService.issue(Role.OWNER, owner.getId(), owner.getBranchId(), branch.getBranchName(), owner.getEmail());
        return AuthResponse.issued(
                issued.token(), Role.OWNER.name(), owner.getId(), owner.getBranchId(), branch.getBranchName(), branch.getStatus(), issued.expiresAt());
    }

    /**
     * Issues a token for a matched Employee, after checking it is still
     * active AND that its Branch is {@code ACTIVE} — unlike an Owner, an
     * Employee has no read-only "consult only" use case, so a suspended or
     * closed Branch blocks the login outright, before any token is issued.
     *
     * @param employee the matched Employee
     * @return the issued-token response
     * @throws AccountDisabledException       if the Employee is deactivated
     * @throws BusinessRuleViolationException if the Employee's Branch is not {@code ACTIVE}
     */
    private AuthResponse issueForEmployee(Employee employee) {
        if (!Boolean.TRUE.equals(employee.getActive())) {
            log.warn("[WARN] [ACCOUNT_DISABLED] issueForEmployee - id={}", employee.getId());
            throw new AccountDisabledException("This account has been disabled");
        }
        Branch branch = loadBranch(employee.getBranchId());
        if (branch.getStatus() != BranchStatus.ACTIVE) {
            log.warn("[WARN] [BRANCH_NOT_ACTIVE] issueForEmployee - id={}, branchId={}, status={}",
                    employee.getId(), branch.getId(), branch.getStatus());
            throw new BusinessRuleViolationException("Cannot log in: branch status is " + branch.getStatus());
        }
        JwtService.IssuedToken issued = jwtService.issue(Role.EMPLOYEE, employee.getId(), employee.getBranchId(), branch.getBranchName(), employee.getEmail());
        return AuthResponse.issued(
                issued.token(), Role.EMPLOYEE.name(), employee.getId(), employee.getBranchId(), branch.getBranchName(), branch.getStatus(), issued.expiresAt());
    }

    /**
     * Looks up a Branch's display name for embedding in login responses and
     * token claims.
     *
     * @param branchId the Branch id to look up
     * @return the Branch's name, or {@code "Unknown branch"} if it cannot be found
     */
    private String branchName(UUID branchId) {
        return branchRepository.findById(branchId).map(Branch::getBranchName).orElse("Unknown branch");
    }

    /**
     * Loads a Branch by id, tolerating a missing row by returning a
     * placeholder rather than failing login outright — mirrors the existing
     * {@link #branchName} fallback behavior.
     *
     * @param branchId the Branch id to look up
     * @return the matching {@link Branch}, or a minimal placeholder if it cannot be found
     */
    private Branch loadBranch(UUID branchId) {
        return branchRepository.findById(branchId)
                .orElseGet(() -> Branch.builder().id(branchId).branchName("Unknown branch").status(BranchStatus.ACTIVE).build());
    }
}
