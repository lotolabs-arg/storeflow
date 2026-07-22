package com.storeflow.dto;

import com.storeflow.model.BranchStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Response returned by every login endpoint.
 * <p>
 * Exactly one of two shapes is populated: when {@code requiresSelection} is
 * {@code false}, {@code token}/{@code role}/{@code accountId}/{@code branchId}/
 * {@code branchName}/{@code branchStatus}/{@code expiresAt} carry the issued
 * session and {@code accounts} is {@code null}; when {@code true}, only
 * {@code accounts} is populated and the caller must call
 * {@code POST /api/auth/login/select}.
 *
 * @param requiresSelection whether the caller must disambiguate between several matching accounts.
 * @param token             the issued JWT, present only when {@code requiresSelection} is {@code false}.
 * @param role              {@code SUPER_ADMIN}, {@code OWNER} or {@code EMPLOYEE}.
 * @param accountId         identifier of the authenticated Owner/Employee, {@code null} for SUPER_ADMIN.
 * @param branchId          the Branch this session is scoped to, {@code null} for SUPER_ADMIN.
 * @param branchName        display name of that Branch.
 * @param branchStatus      that Branch's current {@link BranchStatus}, {@code null} for SUPER_ADMIN — an OWNER may still
 *                          log in with a non-{@code ACTIVE} Branch (to consult data), so the frontend needs this to show
 *                          the read-only warning banner; an EMPLOYEE is blocked outright before a token is ever issued.
 * @param expiresAt         expiration timestamp of the issued token.
 * @param accounts          candidate accounts to choose from, present only when {@code requiresSelection} is {@code true}.
 */
public record AuthResponse(
        boolean requiresSelection,
        String token,
        String role,
        UUID accountId,
        UUID branchId,
        String branchName,
        BranchStatus branchStatus,
        Instant expiresAt,
        List<AccountSummary> accounts
) {

    /**
     * Builds the successful-login shape (no disambiguation needed).
     *
     * @param token        the issued JWT
     * @param role         the authenticated role
     * @param accountId    the authenticated account id, or {@code null} for SUPER_ADMIN
     * @param branchId     the scoped branch id, or {@code null} for SUPER_ADMIN
     * @param branchName   the scoped branch name, or {@code null} for SUPER_ADMIN
     * @param branchStatus the scoped branch's current status, or {@code null} for SUPER_ADMIN
     * @param expiresAt    expiration timestamp of the issued token
     * @return a populated, non-selection {@link AuthResponse}
     */
    public static AuthResponse issued(
            String token, String role, UUID accountId, UUID branchId, String branchName, BranchStatus branchStatus, Instant expiresAt) {
        return new AuthResponse(false, token, role, accountId, branchId, branchName, branchStatus, expiresAt, null);
    }

    /**
     * Builds the disambiguation-required shape.
     *
     * @param accounts the candidate accounts the caller must choose from
     * @return a populated, selection-required {@link AuthResponse}
     */
    public static AuthResponse selectionRequired(List<AccountSummary> accounts) {
        return new AuthResponse(true, null, null, null, null, null, null, null, accounts);
    }
}
