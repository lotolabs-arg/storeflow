package com.storeflow.dto;

import com.storeflow.model.BranchStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Request payload to change only the {@link BranchStatus} of a Branch
 * (e.g. suspend or close it), without touching its other fields.
 *
 * @param status the new lifecycle status
 */
public record BranchStatusUpdateRequest(

        @NotNull(message = "status is required")
        BranchStatus status
) {
}
