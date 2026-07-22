package com.storeflow.dto;

import java.util.UUID;

/**
 * One candidate account offered by {@code POST /api/auth/login} when the
 * submitted email/password pair matches more than one account.
 *
 * @param accountId  identifier of the Owner or Employee row.
 * @param role       {@code OWNER} or {@code EMPLOYEE}.
 * @param branchId   the Branch this account belongs to.
 * @param branchName display name of that Branch, to help the user recognize it.
 */
public record AccountSummary(
        UUID accountId,
        String role,
        UUID branchId,
        String branchName
) {
}
