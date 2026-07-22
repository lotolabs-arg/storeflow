package com.storeflow.dto;

import com.storeflow.model.BranchStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Read-only representation of a {@link com.storeflow.model.Branch} returned by the API.
 *
 * @param id                 Branch identifier.
 * @param ownerCUIL          CUIL of the branch owner.
 * @param branchName         Display name of the store location.
 * @param fiscalAddress      Fiscal/registered address of the branch.
 * @param latitude           Optional geographic latitude.
 * @param longitude          Optional geographic longitude.
 * @param status             Current lifecycle status.
 * @param allowNegativeStock whether a sale here may push a Product's stock below zero instead of being rejected.
 * @param ticketFooterText   custom footer text for this branch's sale receipts, if any.
 * @param createdAt          Timestamp the branch was created.
 * @param owner              The Branch's principal user.
 */
public record BranchResponse(
        UUID id,
        String ownerCUIL,
        String branchName,
        String fiscalAddress,
        Double latitude,
        Double longitude,
        BranchStatus status,
        Boolean allowNegativeStock,
        String ticketFooterText,
        Instant createdAt,
        OwnerResponse owner
) {
}
