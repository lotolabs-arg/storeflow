package com.storeflow.controller;

import com.storeflow.dto.BranchRequest;
import com.storeflow.dto.BranchResponse;
import com.storeflow.dto.BranchStatusUpdateRequest;
import com.storeflow.mapper.BranchMapper;
import com.storeflow.mapper.OwnerMapper;
import com.storeflow.model.Branch;
import com.storeflow.service.BranchService;
import com.storeflow.service.BranchService.BranchWithOwner;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * REST endpoints for managing {@link Branch}, the tenant root entity, together
 * with its Owner.
 * <p>
 * Branch creation, cross-branch listing, and status transitions are
 * SUPER_ADMIN-only, matching the roles matrix in {@code README.md}. Reading or
 * updating a single branch is also open to that branch's own Owner.
 */
@Slf4j
@RestController
@RequestMapping("/api/branches")
@RequiredArgsConstructor
public class BranchController {

    private final BranchService branchService;
    private final BranchMapper branchMapper;
    private final OwnerMapper ownerMapper;

    /**
     * Creates a new branch together with its owner. SUPER_ADMIN only.
     *
     * @param request the branch and nested owner data to create
     * @return {@code 201 Created} with the persisted branch and owner
     */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PostMapping
    public ResponseEntity<BranchResponse> create(@Valid @RequestBody BranchRequest request) {
        log.info("[INFO] [START] POST /api/branches - ownerCUIL={}", request.ownerCUIL());
        BranchWithOwner created = branchService.create(request);
        log.info("[INFO] [END] POST /api/branches - id={}", created.branch().getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(created));
    }

    /**
     * Fetches a single branch by id, together with its owner. SUPER_ADMIN, or
     * the Owner of that same branch.
     *
     * @param id the branch id
     * @return {@code 200 OK} with the matching branch and owner
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or (hasRole('OWNER') and #id == authentication.principal.branchId())")
    @GetMapping("/{id}")
    public ResponseEntity<BranchResponse> getById(@PathVariable UUID id) {
        log.info("[INFO] [START] GET /api/branches/{}", id);
        BranchWithOwner found = branchService.getById(id);
        log.info("[INFO] [END] GET /api/branches/{} - status={}", id, found.branch().getStatus());
        return ResponseEntity.ok(toResponse(found));
    }

    /**
     * Lists branches, together with each one's owner. SUPER_ADMIN only. With
     * {@code ownerCUIL}, filters to that owner's branches (bulk platform-wide
     * operations, per {@code README.md}); without it, returns every branch in
     * the system, sorted by name — the platform-wide listing for the
     * SUPER_ADMIN panel.
     *
     * @param ownerCUIL optional owner CUIL to filter by; {@code null} lists every branch
     * @return {@code 200 OK} with the matching branches
     */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @GetMapping
    public ResponseEntity<List<BranchResponse>> list(@RequestParam(required = false) String ownerCUIL) {
        log.info("[INFO] [START] GET /api/branches - ownerCUIL={}", ownerCUIL);
        List<BranchWithOwner> found = (ownerCUIL == null || ownerCUIL.isBlank())
                ? branchService.getAll()
                : branchService.getByOwnerCUIL(ownerCUIL);
        List<BranchResponse> branches = found.stream()
                .map(this::toResponse)
                .toList();
        log.info("[INFO] [END] GET /api/branches - ownerCUIL={}, count={}", ownerCUIL, branches.size());
        return ResponseEntity.ok(branches);
    }

    /**
     * Fully updates a branch's editable fields and its owner's profile fields.
     * SUPER_ADMIN, or the Owner of that same branch.
     *
     * @param id      the branch id to update
     * @param request the new field values
     * @return {@code 200 OK} with the updated branch and owner
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or (hasRole('OWNER') and #id == authentication.principal.branchId())")
    @PutMapping("/{id}")
    public ResponseEntity<BranchResponse> update(@PathVariable UUID id, @Valid @RequestBody BranchRequest request) {
        log.info("[INFO] [START] PUT /api/branches/{}", id);
        BranchWithOwner updated = branchService.update(id, request);
        log.info("[INFO] [END] PUT /api/branches/{} - status={}", id, updated.branch().getStatus());
        return ResponseEntity.ok(toResponse(updated));
    }

    /**
     * Transitions a branch to a new lifecycle status. SUPER_ADMIN only.
     *
     * @param id      the branch id to update
     * @param request the requested status transition
     * @return {@code 200 OK} with the updated branch
     */
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PatchMapping("/{id}/status")
    public ResponseEntity<BranchResponse> updateStatus(@PathVariable UUID id, @Valid @RequestBody BranchStatusUpdateRequest request) {
        log.info("[INFO] [START] PATCH /api/branches/{}/status - requestedStatus={}", id, request.status());
        BranchWithOwner updated = branchService.updateStatus(id, request);
        log.info("[INFO] [END] PATCH /api/branches/{}/status - newStatus={}", id, updated.branch().getStatus());
        return ResponseEntity.ok(toResponse(updated));
    }

    /**
     * Composes the API response from a branch and its owner, each translated
     * by their own mapper.
     *
     * @param branchWithOwner the branch and owner to combine
     * @return the combined {@link BranchResponse}
     */
    private BranchResponse toResponse(BranchWithOwner branchWithOwner) {
        BranchResponse base = branchMapper.toResponse(branchWithOwner.branch());
        return new BranchResponse(
                base.id(),
                base.ownerCUIL(),
                base.branchName(),
                base.fiscalAddress(),
                base.latitude(),
                base.longitude(),
                base.status(),
                base.allowNegativeStock(),
                base.ticketFooterText(),
                base.createdAt(),
                ownerMapper.toResponse(branchWithOwner.owner())
        );
    }
}
