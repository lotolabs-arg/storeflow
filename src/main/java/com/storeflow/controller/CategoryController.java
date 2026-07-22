package com.storeflow.controller;

import com.storeflow.dto.CategoryActiveUpdateRequest;
import com.storeflow.dto.CategoryCreateRequest;
import com.storeflow.dto.CategoryResponse;
import com.storeflow.dto.CategoryUpdateRequest;
import com.storeflow.mapper.CategoryMapper;
import com.storeflow.model.Category;
import com.storeflow.service.CategoryService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * REST endpoints for {@link Category} management: creation under a Branch,
 * listing, renaming, and enabling/disabling.
 * <p>
 * Endpoints scoped by {@code branchId} in the URL enforce access directly via
 * {@code @PreAuthorize}. Endpoints scoped only by the Category's own
 * {@code id} (no branchId in the path) additionally rely on a service-layer
 * ownership check, since the Category's branch is only known once it is
 * loaded from the database.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;
    private final CategoryMapper categoryMapper;

    /**
     * Creates a new Category under a Branch. SUPER_ADMIN, or the Owner of
     * that same branch.
     *
     * @param branchId the Branch to create the Category under
     * @param request  the Category data to create
     * @return {@code 201 Created} with the persisted Category
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or (hasRole('OWNER') and #branchId == authentication.principal.branchId())")
    @PostMapping("/api/branches/{branchId}/categories")
    public ResponseEntity<CategoryResponse> create(@PathVariable UUID branchId, @Valid @RequestBody CategoryCreateRequest request) {
        log.info("[INFO] [START] POST /api/branches/{}/categories - name={}", branchId, request.name());
        Category category = categoryService.create(branchId, request);
        log.info("[INFO] [END] POST /api/branches/{}/categories - id={}", branchId, category.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(categoryMapper.toResponse(category));
    }

    /**
     * Lists every Category belonging to a Branch, optionally filtered by its
     * active flag. SUPER_ADMIN, or any OWNER/EMPLOYEE of that same branch —
     * Employees need read access here to assign a Category to a Product even
     * though they cannot create or edit Categories themselves.
     *
     * @param branchId the Branch id to filter by
     * @param active   optional active flag filter
     * @return {@code 200 OK} with the matching Categories
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or #branchId == authentication.principal.branchId()")
    @GetMapping("/api/branches/{branchId}/categories")
    public ResponseEntity<List<CategoryResponse>> getByBranchId(@PathVariable UUID branchId,
                                                                 @RequestParam(required = false) Boolean active) {
        log.info("[INFO] [START] GET /api/branches/{}/categories - active={}", branchId, active);
        List<CategoryResponse> categories = categoryService.getByBranchId(branchId, active).stream()
                .map(categoryMapper::toResponse)
                .toList();
        log.info("[INFO] [END] GET /api/branches/{}/categories - count={}", branchId, categories.size());
        return ResponseEntity.ok(categories);
    }

    /**
     * Renames an existing Category. SUPER_ADMIN, or the Owner of that
     * Category's branch — verified inside {@code CategoryService}.
     *
     * @param id      the Category id to update
     * @param request the new name
     * @return {@code 200 OK} with the updated Category
     */
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OWNER')")
    @PatchMapping("/api/categories/{id}")
    public ResponseEntity<CategoryResponse> update(@PathVariable UUID id, @Valid @RequestBody CategoryUpdateRequest request) {
        log.info("[INFO] [START] PATCH /api/categories/{}", id);
        Category category = categoryService.update(id, request);
        log.info("[INFO] [END] PATCH /api/categories/{}", id);
        return ResponseEntity.ok(categoryMapper.toResponse(category));
    }

    /**
     * Enables or disables a Category. SUPER_ADMIN, or the Owner of that
     * Category's branch — verified inside {@code CategoryService}.
     *
     * @param id      the Category id to update
     * @param request the new active flag value
     * @return {@code 200 OK} with the updated Category
     */
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OWNER')")
    @PatchMapping("/api/categories/{id}/active")
    public ResponseEntity<CategoryResponse> updateActive(@PathVariable UUID id, @Valid @RequestBody CategoryActiveUpdateRequest request) {
        log.info("[INFO] [START] PATCH /api/categories/{}/active - requestedActive={}", id, request.active());
        Category category = categoryService.updateActive(id, request);
        log.info("[INFO] [END] PATCH /api/categories/{}/active - newActive={}", id, category.getActive());
        return ResponseEntity.ok(categoryMapper.toResponse(category));
    }
}
