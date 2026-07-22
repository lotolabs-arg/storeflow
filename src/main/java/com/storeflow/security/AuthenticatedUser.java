package com.storeflow.security;

import java.util.UUID;

/**
 * Identity extracted from a validated JWT, used as the Spring Security principal
 * for every authenticated request.
 *
 * @param role       the authenticated role.
 * @param accountId  the Owner/Employee id, or {@code null} for SUPER_ADMIN.
 * @param branchId   the scoped branch id, or {@code null} for SUPER_ADMIN.
 * @param branchName the scoped branch name, or {@code null} for SUPER_ADMIN.
 * @param email      the account's login email.
 */
public record AuthenticatedUser(
        Role role,
        UUID accountId,
        UUID branchId,
        String branchName,
        String email
) {
}
