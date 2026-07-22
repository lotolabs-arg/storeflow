package com.storeflow.controller;

import com.storeflow.dto.BranchPaymentMethodActiveUpdateRequest;
import com.storeflow.dto.BranchPaymentMethodResponse;
import com.storeflow.dto.BranchPaymentMethodUpdateRequest;
import com.storeflow.mapper.BranchPaymentMethodMapper;
import com.storeflow.model.BranchPaymentMethod;
import com.storeflow.model.PaymentType;
import com.storeflow.service.BranchPaymentMethodService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * REST endpoints for {@link BranchPaymentMethod} configuration.
 * <p>
 * There is no create endpoint — one row per {@link PaymentType} is seeded
 * automatically when the Branch is created (see {@code BranchService}).
 * Every endpoint here is scoped by {@code branchId} in the URL, so access is
 * enforced directly via {@code @PreAuthorize} without needing a
 * service-layer ownership check.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class BranchPaymentMethodController {

    private final BranchPaymentMethodService branchPaymentMethodService;
    private final BranchPaymentMethodMapper branchPaymentMethodMapper;

    /**
     * Lists every payment method configuration row belonging to a Branch,
     * optionally filtered by its active flag. SUPER_ADMIN, or any
     * OWNER/EMPLOYEE of that same branch — the POS checkout screen needs
     * this to show the automatic surcharge/discount per payment method.
     *
     * @param branchId the Branch id to filter by
     * @param active   optional active flag filter
     * @return {@code 200 OK} with the matching rows
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or #branchId == authentication.principal.branchId()")
    @GetMapping("/api/branches/{branchId}/payment-methods")
    public ResponseEntity<List<BranchPaymentMethodResponse>> getByBranchId(@PathVariable UUID branchId,
                                                                            @RequestParam(required = false) Boolean active) {
        log.info("[INFO] [START] GET /api/branches/{}/payment-methods - active={}", branchId, active);
        List<BranchPaymentMethodResponse> methods = branchPaymentMethodService.getByBranchId(branchId, active).stream()
                .map(branchPaymentMethodMapper::toResponse)
                .toList();
        log.info("[INFO] [END] GET /api/branches/{}/payment-methods - count={}", branchId, methods.size());
        return ResponseEntity.ok(methods);
    }

    /**
     * Changes the surcharge/discount percentage and direction for a single
     * payment method within a Branch. SUPER_ADMIN, or the Owner of that same branch.
     *
     * @param branchId    the Branch id to update within
     * @param paymentType the payment method to update
     * @param request     the new percentage and direction
     * @return {@code 200 OK} with the updated row
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or (hasRole('OWNER') and #branchId == authentication.principal.branchId())")
    @PatchMapping("/api/branches/{branchId}/payment-methods/{paymentType}")
    public ResponseEntity<BranchPaymentMethodResponse> update(@PathVariable UUID branchId,
                                                                @PathVariable PaymentType paymentType,
                                                                @Valid @RequestBody BranchPaymentMethodUpdateRequest request) {
        log.info("[INFO] [START] PATCH /api/branches/{}/payment-methods/{}", branchId, paymentType);
        BranchPaymentMethod updated = branchPaymentMethodService.update(branchId, paymentType, request);
        log.info("[INFO] [END] PATCH /api/branches/{}/payment-methods/{}", branchId, paymentType);
        return ResponseEntity.ok(branchPaymentMethodMapper.toResponse(updated));
    }

    /**
     * Enables or disables a payment method configuration at checkout.
     * SUPER_ADMIN, or the Owner of that same branch.
     *
     * @param branchId    the Branch id to update within
     * @param paymentType the payment method to update
     * @param request     the new active flag value
     * @return {@code 200 OK} with the updated row
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or (hasRole('OWNER') and #branchId == authentication.principal.branchId())")
    @PatchMapping("/api/branches/{branchId}/payment-methods/{paymentType}/active")
    public ResponseEntity<BranchPaymentMethodResponse> updateActive(@PathVariable UUID branchId,
                                                                      @PathVariable PaymentType paymentType,
                                                                      @Valid @RequestBody BranchPaymentMethodActiveUpdateRequest request) {
        log.info("[INFO] [START] PATCH /api/branches/{}/payment-methods/{}/active - requestedActive={}", branchId, paymentType, request.active());
        BranchPaymentMethod updated = branchPaymentMethodService.updateActive(branchId, paymentType, request);
        log.info("[INFO] [END] PATCH /api/branches/{}/payment-methods/{}/active - newActive={}", branchId, paymentType, updated.getActive());
        return ResponseEntity.ok(branchPaymentMethodMapper.toResponse(updated));
    }
}
