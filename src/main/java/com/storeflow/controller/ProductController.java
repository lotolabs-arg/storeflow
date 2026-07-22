package com.storeflow.controller;

import com.storeflow.dto.ProductActiveUpdateRequest;
import com.storeflow.dto.ProductCreateRequest;
import com.storeflow.dto.ProductResponse;
import com.storeflow.dto.ProductUpdateRequest;
import com.storeflow.mapper.ProductMapper;
import com.storeflow.model.Product;
import com.storeflow.service.ProductService;
import com.storeflow.service.ProductService.ProductWithCategory;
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
 * REST endpoints for {@link Product} management: creation with initial
 * stock, catalog lookups, a single unified edit (catalog + cost/margin/stock
 * together), and enabling/disabling.
 * <p>
 * Endpoints scoped by {@code branchId} in the URL enforce access directly via
 * {@code @PreAuthorize}. Endpoints scoped only by the Product's own
 * {@code id} (no branchId in the path) additionally rely on a service-layer
 * ownership check, since the Product's branch is only known once it is
 * loaded from the database.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final ProductMapper productMapper;

    /**
     * Creates a new Product under a Branch, together with its initial stock.
     * SUPER_ADMIN, or any OWNER/EMPLOYEE of that same branch.
     *
     * @param branchId the Branch to create the Product under
     * @param request  the Product data to create
     * @return {@code 201 Created} with the persisted Product
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or #branchId == authentication.principal.branchId()")
    @PostMapping("/api/branches/{branchId}/products")
    public ResponseEntity<ProductResponse> create(@PathVariable UUID branchId, @Valid @RequestBody ProductCreateRequest request) {
        log.info("[INFO] [START] POST /api/branches/{}/products - name={}", branchId, request.name());
        ProductWithCategory created = productService.create(branchId, request);
        log.info("[INFO] [END] POST /api/branches/{}/products - id={}", branchId, created.product().getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(created));
    }

    /**
     * Lists every Product belonging to a Branch, optionally filtered by a
     * name/barcode search term, a Category, its active flag, and/or whether
     * it is currently below its configured low-stock threshold.
     * SUPER_ADMIN, or any OWNER/EMPLOYEE of that same branch.
     *
     * @param branchId          the Branch id to filter by
     * @param search            optional name/barcode search term
     * @param categoryId        optional Category filter
     * @param active            optional active flag filter
     * @param belowMinimumStock optional low-stock filter
     * @return {@code 200 OK} with the matching Products
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or #branchId == authentication.principal.branchId()")
    @GetMapping("/api/branches/{branchId}/products")
    public ResponseEntity<List<ProductResponse>> getByBranchId(@PathVariable UUID branchId,
                                                                @RequestParam(required = false) String search,
                                                                @RequestParam(required = false) UUID categoryId,
                                                                @RequestParam(required = false) Boolean active,
                                                                @RequestParam(required = false) Boolean belowMinimumStock) {
        log.info("[INFO] [START] GET /api/branches/{}/products - search={}, categoryId={}, active={}, belowMinimumStock={}",
                branchId, search, categoryId, active, belowMinimumStock);
        List<ProductResponse> products = productService.getByBranchId(branchId, search, categoryId, active, belowMinimumStock).stream()
                .map(this::toResponse)
                .toList();
        log.info("[INFO] [END] GET /api/branches/{}/products - count={}", branchId, products.size());
        return ResponseEntity.ok(products);
    }

    /**
     * Looks up a Product by barcode within a Branch, for the POS scanning
     * flow. SUPER_ADMIN, or any OWNER/EMPLOYEE of that same branch.
     *
     * @param branchId the Branch id to search by
     * @param barcode  the barcode to search by
     * @return {@code 200 OK} with the matching Product
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or #branchId == authentication.principal.branchId()")
    @GetMapping("/api/branches/{branchId}/products/barcode/{barcode}")
    public ResponseEntity<ProductResponse> getByBarcode(@PathVariable UUID branchId, @PathVariable String barcode) {
        log.info("[INFO] [START] GET /api/branches/{}/products/barcode/{}", branchId, barcode);
        ProductWithCategory found = productService.getByBarcode(branchId, barcode);
        log.info("[INFO] [END] GET /api/branches/{}/products/barcode/{} - id={}", branchId, barcode, found.product().getId());
        return ResponseEntity.ok(toResponse(found));
    }

    /**
     * Fetches a single Product by id. SUPER_ADMIN, or any OWNER/EMPLOYEE of
     * that Product's own branch — verified inside {@code ProductService}.
     *
     * @param id the Product id
     * @return {@code 200 OK} with the matching Product
     */
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OWNER', 'EMPLOYEE')")
    @GetMapping("/api/products/{id}")
    public ResponseEntity<ProductResponse> getById(@PathVariable UUID id) {
        log.info("[INFO] [START] GET /api/products/{}", id);
        ProductWithCategory found = productService.getById(id);
        log.info("[INFO] [END] GET /api/products/{} - active={}", id, found.product().getActive());
        return ResponseEntity.ok(toResponse(found));
    }

    /**
     * Updates a Product from the single edit screen: catalog fields (name,
     * category, barcode, unitType, fractionable, minimumStock) together with
     * cost, margin and stock, all in one call — the front end shows one
     * form, pre-filled from {@code GET /api/products/{id}}, and submits it
     * back as-is; fields the user doesn't touch simply round-trip unchanged.
     * {@code inStock} is the new total stock (overwrites, does not add), and
     * {@code salePrice} is recomputed here from the (possibly just-updated)
     * cost/margin. SUPER_ADMIN, or any OWNER/EMPLOYEE of that Product's own
     * branch — verified inside {@code ProductService}.
     *
     * @param id      the Product id to update
     * @param request the full set of field values
     * @return {@code 200 OK} with the updated Product
     */
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OWNER', 'EMPLOYEE')")
    @PatchMapping("/api/products/{id}")
    public ResponseEntity<ProductResponse> update(@PathVariable UUID id, @Valid @RequestBody ProductUpdateRequest request) {
        log.info("[INFO] [START] PATCH /api/products/{}", id);
        ProductWithCategory updated = productService.update(id, request);
        log.info("[INFO] [END] PATCH /api/products/{} - newSalePrice={}, newStock={}",
                id, updated.product().getSalePrice(), updated.product().getInStock());
        return ResponseEntity.ok(toResponse(updated));
    }

    /**
     * Enables or disables a Product. SUPER_ADMIN, or the Owner of that
     * Product's branch — verified inside {@code ProductService}. Employees
     * cannot toggle a Product's availability.
     *
     * @param id      the Product id to update
     * @param request the new active flag value
     * @return {@code 200 OK} with the updated Product
     */
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OWNER')")
    @PatchMapping("/api/products/{id}/active")
    public ResponseEntity<ProductResponse> updateActive(@PathVariable UUID id, @Valid @RequestBody ProductActiveUpdateRequest request) {
        log.info("[INFO] [START] PATCH /api/products/{}/active - requestedActive={}", id, request.active());
        ProductWithCategory updated = productService.updateActive(id, request);
        log.info("[INFO] [END] PATCH /api/products/{}/active - newActive={}", id, updated.product().getActive());
        return ResponseEntity.ok(toResponse(updated));
    }

    /**
     * Composes the API response from a Product and its Category.
     *
     * @param productWithCategory the Product and Category to combine
     * @return the combined {@link ProductResponse}
     */
    private ProductResponse toResponse(ProductWithCategory productWithCategory) {
        return productMapper.toResponse(productWithCategory.product(), productWithCategory.category());
    }
}
