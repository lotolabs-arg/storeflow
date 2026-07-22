package com.storeflow.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload to create or fully update a {@link com.storeflow.model.Branch}.
 * <p>
 * On creation, {@code owner} is required and a matching {@code Owner} row is
 * persisted together with the Branch in a single transaction — a Branch never
 * exists without its Owner. On a full update, {@code owner} is still accepted
 * for symmetry but its fields are applied to the existing Owner in place.
 *
 * @param ownerCUIL          CUIL of the branch owner. Grouping key across branches, not a login credential.
 * @param branchName         Display name of the store location.
 * @param fiscalAddress      Fiscal/registered address of the branch.
 * @param latitude           Optional geographic latitude.
 * @param longitude          Optional geographic longitude.
 * @param allowNegativeStock whether a sale here may push a Product's stock below zero instead of being rejected.
 * @param ticketFooterText   optional custom footer text for this branch's sale receipts; {@code null} means none.
 * @param owner              Data for the Branch's principal user.
 */
public record BranchRequest(

        @NotBlank(message = "ownerCUIL is required")
        String ownerCUIL,

        @NotBlank(message = "branchName is required")
        String branchName,

        @NotBlank(message = "fiscalAddress is required")
        String fiscalAddress,

        Double latitude,

        Double longitude,

        @NotNull(message = "allowNegativeStock is required")
        Boolean allowNegativeStock,

        String ticketFooterText,

        @NotNull(message = "owner is required")
        @Valid
        OwnerCreateRequest owner
) {
}
