package com.storeflow.controller;

import com.storeflow.dto.OwnerActiveUpdateRequest;
import com.storeflow.dto.OwnerPasswordChangeRequest;
import com.storeflow.dto.OwnerPasswordResetRequest;
import com.storeflow.dto.OwnerResponse;
import com.storeflow.mapper.OwnerMapper;
import com.storeflow.model.Owner;
import com.storeflow.service.OwnerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * REST endpoints for {@link Owner} account management: password changes/resets
 * and enabling or disabling login access. Owner creation is not exposed here —
 * see {@code BranchController}, which creates a Branch and its Owner together.
 */
@Slf4j
@RestController
@RequestMapping("/api/owners")
@RequiredArgsConstructor
public class OwnerController {

    private final OwnerService ownerService;
    private final OwnerMapper ownerMapper;

    /**
     * Applies a self-service password change after verifying the current
     * password. Only the Owner acting on their own account may call this.
     *
     * @param id      the Owner id to update
     * @param request the old and new passwords
     * @return {@code 204 No Content}
     */
    @PreAuthorize("hasRole('OWNER') and #id == authentication.principal.accountId()")
    @PatchMapping("/{id}/password")
    public ResponseEntity<Void> changePassword(@PathVariable UUID id, @Valid @RequestBody OwnerPasswordChangeRequest request) {
        log.info("[INFO] [START] PATCH /api/owners/{}/password", id);
        ownerService.changePassword(id, request);
        log.info("[INFO] [END] PATCH /api/owners/{}/password", id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Applies an admin-driven password reset, without requiring the previous
     * password. SUPER_ADMIN only.
     *
     * @param id      the Owner id to update
     * @param request the new password to set
     * @return {@code 204 No Content}
     */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PostMapping("/{id}/password/reset")
    public ResponseEntity<Void> resetPassword(@PathVariable UUID id, @Valid @RequestBody OwnerPasswordResetRequest request) {
        log.info("[INFO] [START] POST /api/owners/{}/password/reset", id);
        ownerService.resetPassword(id, request);
        log.info("[INFO] [END] POST /api/owners/{}/password/reset", id);
        return ResponseEntity.noContent().build();
    }

    /**
     * Enables or disables an Owner's ability to log in. SUPER_ADMIN only.
     *
     * @param id      the Owner id to update
     * @param request the new active flag value
     * @return {@code 200 OK} with the updated Owner
     */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PatchMapping("/{id}/active")
    public ResponseEntity<OwnerResponse> updateActive(@PathVariable UUID id, @Valid @RequestBody OwnerActiveUpdateRequest request) {
        log.info("[INFO] [START] PATCH /api/owners/{}/active - requestedActive={}", id, request.active());
        Owner owner = ownerService.updateActive(id, request);
        log.info("[INFO] [END] PATCH /api/owners/{}/active - newActive={}", id, owner.getActive());
        return ResponseEntity.ok(ownerMapper.toResponse(owner));
    }
}
