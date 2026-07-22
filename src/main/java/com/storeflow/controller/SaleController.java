package com.storeflow.controller;

import com.storeflow.dto.SaleCreateRequest;
import com.storeflow.dto.SaleItemResponse;
import com.storeflow.dto.SalePaymentMethodResponse;
import com.storeflow.dto.SaleResponse;
import com.storeflow.exception.ResourceNotFoundException;
import com.storeflow.mapper.SaleItemMapper;
import com.storeflow.mapper.SalePaymentMethodMapper;
import com.storeflow.model.Employee;
import com.storeflow.model.Owner;
import com.storeflow.model.Sale;
import com.storeflow.model.SaleStatus;
import com.storeflow.model.SellerType;
import com.storeflow.repository.EmployeeRepository;
import com.storeflow.repository.OwnerRepository;
import com.storeflow.service.SaleService;
import com.storeflow.service.SaleService.SaleDetails;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * REST endpoints for {@link Sale} management: checkout creation, lookup, and
 * cancellation.
 * <p>
 * Endpoints scoped by {@code branchId} in the URL enforce access directly via
 * {@code @PreAuthorize}. Endpoints scoped only by the Sale's own {@code id}
 * (no branchId in the path) additionally rely on a service-layer ownership
 * check, since the Sale's branch is only known once it is loaded from the
 * database.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class SaleController {

    private final SaleService saleService;
    private final SaleItemMapper saleItemMapper;
    private final SalePaymentMethodMapper salePaymentMethodMapper;
    private final OwnerRepository ownerRepository;
    private final EmployeeRepository employeeRepository;

    /**
     * Creates a new Sale at a Branch. Any OWNER or EMPLOYEE of that same
     * branch — SUPER_ADMIN cannot operate the POS.
     *
     * @param branchId the Branch this sale is made at
     * @param request  the items and payments for this sale
     * @return {@code 201 Created} with the persisted Sale
     */
    @PreAuthorize("(hasRole('OWNER') or hasRole('EMPLOYEE')) and #branchId == authentication.principal.branchId()")
    @PostMapping("/api/branches/{branchId}/sales")
    public ResponseEntity<SaleResponse> create(@PathVariable UUID branchId, @Valid @RequestBody SaleCreateRequest request) {
        log.info("[INFO] [START] POST /api/branches/{}/sales - itemCount={}, paymentCount={}",
                branchId, request.items().size(), request.payments().size());
        SaleDetails created = saleService.create(branchId, request);
        log.info("[INFO] [END] POST /api/branches/{}/sales - id={}, amount={}", branchId, created.sale().getId(), created.sale().getAmount());
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(created, new HashMap<>()));
    }

    /**
     * Lists every Sale belonging to a Branch, optionally filtered by status.
     * SUPER_ADMIN, or any OWNER/EMPLOYEE of that same branch — an EMPLOYEE
     * caller only ever sees Sales they made themselves, filtered inside
     * {@code SaleService}.
     *
     * @param branchId the Branch id to filter by
     * @param status   optional status filter
     * @return {@code 200 OK} with the matching Sales
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or #branchId == authentication.principal.branchId()")
    @GetMapping("/api/branches/{branchId}/sales")
    public ResponseEntity<List<SaleResponse>> getByBranchId(@PathVariable UUID branchId,
                                                             @RequestParam(required = false) SaleStatus status) {
        log.info("[INFO] [START] GET /api/branches/{}/sales - status={}", branchId, status);
        Map<String, String> sellerNameCache = new HashMap<>();
        List<SaleResponse> sales = saleService.getByBranchId(branchId, status).stream()
                .map(details -> toResponse(details, sellerNameCache))
                .toList();
        log.info("[INFO] [END] GET /api/branches/{}/sales - count={}", branchId, sales.size());
        return ResponseEntity.ok(sales);
    }

    /**
     * Fetches a single Sale by id. SUPER_ADMIN, an OWNER of that Sale's
     * branch, or an EMPLOYEE who made that specific sale — verified inside
     * {@code SaleService}.
     *
     * @param id the Sale id
     * @return {@code 200 OK} with the matching Sale
     */
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OWNER', 'EMPLOYEE')")
    @GetMapping("/api/sales/{id}")
    public ResponseEntity<SaleResponse> getById(@PathVariable UUID id) {
        log.info("[INFO] [START] GET /api/sales/{}", id);
        SaleDetails found = saleService.getById(id);
        log.info("[INFO] [END] GET /api/sales/{}", id);
        return ResponseEntity.ok(toResponse(found, new HashMap<>()));
    }

    /**
     * Cancels a Sale, reversing its stock and running-tab effects.
     * SUPER_ADMIN, or any OWNER/EMPLOYEE of that Sale's own branch — any of
     * them may cancel any Sale in the branch, not only their own — verified
     * inside {@code SaleService}.
     *
     * @param id the Sale id to cancel
     * @return {@code 200 OK} with the updated Sale
     */
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OWNER', 'EMPLOYEE')")
    @PostMapping("/api/sales/{id}/cancel")
    public ResponseEntity<SaleResponse> cancel(@PathVariable UUID id) {
        log.info("[INFO] [START] POST /api/sales/{}/cancel", id);
        SaleDetails cancelled = saleService.cancel(id);
        log.info("[INFO] [END] POST /api/sales/{}/cancel", id);
        return ResponseEntity.ok(toResponse(cancelled, new HashMap<>()));
    }

    /**
     * Composes the API response from a Sale's full details, converting each
     * item and payment portion before assembling the top-level Sale response.
     * Built directly rather than through a MapStruct mapper, since the
     * target record mixes flat Sale fields with two already-converted lists.
     *
     * @param details         the Sale, items and payments to combine
     * @param sellerNameCache a per-call cache of already-resolved seller
     *                        names, keyed by {@code sellerType + ":" + sellerId}
     *                        — callers listing several Sales pass the same
     *                        map across the whole stream so each seller is
     *                        only looked up once; single-Sale endpoints pass
     *                        a fresh empty map
     * @return the combined {@link SaleResponse}
     */
    private SaleResponse toResponse(SaleDetails details, Map<String, String> sellerNameCache) {
        List<SaleItemResponse> items = details.items().stream()
                .map(detail -> saleItemMapper.toResponse(detail.saleItem(), detail.product()))
                .toList();
        List<SalePaymentMethodResponse> payments = details.payments().stream()
                .map(detail -> salePaymentMethodMapper.toResponse(detail.salePaymentMethod(), detail.branchPaymentMethod()))
                .toList();
        Sale sale = details.sale();
        String sellerName = resolveSellerName(sale.getSellerType(), sale.getSellerId(), sellerNameCache);
        return new SaleResponse(
                sale.getId(),
                sale.getBranchId(),
                sale.getSellerType(),
                sale.getSellerId(),
                sellerName,
                sale.getClientId(),
                sale.getAmount(),
                sale.getAdjustmentAmount(),
                sale.getAdjustmentDescription(),
                sale.getFeePaymentType(),
                sale.getFeePercentage(),
                sale.getFeeIsSurcharge(),
                sale.getFeeAmount(),
                sale.getFiscallyInvoiced(),
                sale.getSaleDate(),
                sale.getStatus(),
                sale.getCancelledBy(),
                items,
                payments
        );
    }

    /**
     * Resolves a seller's display name from {@code Owner.fullName} or
     * {@code Employee.fullName}, depending on {@code sellerType} — same
     * approach as {@code ReportService#resolveSellerName}. Results are
     * memoized in {@code sellerNameCache} for the duration of a single
     * request, since a branch typically has few distinct sellers.
     *
     * @param sellerType      whether the seller is the Branch's Owner or an Employee
     * @param sellerId        resolves to {@code Owner.id} or {@code Employee.id} depending on {@code sellerType}
     * @param sellerNameCache the per-call memoization cache to read from and populate
     * @return the seller's display name
     * @throws ResourceNotFoundException if no matching Owner/Employee exists
     */
    private String resolveSellerName(SellerType sellerType, UUID sellerId, Map<String, String> sellerNameCache) {
        String cacheKey = sellerType + ":" + sellerId;
        return sellerNameCache.computeIfAbsent(cacheKey, key -> {
            if (sellerType == SellerType.OWNER) {
                return ownerRepository.findById(sellerId)
                        .map(Owner::getFullName)
                        .orElseThrow(() -> {
                            log.error("[ERROR] [FAIL] resolveSellerName - owner not found, sellerId={}", sellerId);
                            return new ResourceNotFoundException("Owner not found: " + sellerId);
                        });
            }
            return employeeRepository.findById(sellerId)
                    .map(Employee::getFullName)
                    .orElseThrow(() -> {
                        log.error("[ERROR] [FAIL] resolveSellerName - employee not found, sellerId={}", sellerId);
                        return new ResourceNotFoundException("Employee not found: " + sellerId);
                    });
        });
    }
}
