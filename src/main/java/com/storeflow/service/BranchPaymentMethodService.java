package com.storeflow.service;

import com.storeflow.dto.BranchPaymentMethodActiveUpdateRequest;
import com.storeflow.dto.BranchPaymentMethodUpdateRequest;
import com.storeflow.exception.ResourceNotFoundException;
import com.storeflow.mapper.BranchPaymentMethodMapper;
import com.storeflow.model.BranchPaymentMethod;
import com.storeflow.model.PaymentType;
import com.storeflow.repository.BranchPaymentMethodRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Business logic for {@link BranchPaymentMethod}.
 * <p>
 * Unlike every other service in the system, this one exposes no create or
 * delete operation — {@link #seedForBranch(UUID)} is the only way rows come
 * into existence, called once by {@code BranchService} in the same
 * transaction as the Branch itself. From then on, only {@code percentage},
 * {@code isSurcharge} and {@code active} can change.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BranchPaymentMethodService {

    private final BranchPaymentMethodRepository branchPaymentMethodRepository;
    private final BranchPaymentMethodMapper branchPaymentMethodMapper;

    /**
     * Seeds one {@link BranchPaymentMethod} row per {@link PaymentType} for a
     * newly created Branch, each starting with {@code percentage=0},
     * {@code isSurcharge=false} and {@code active=true} — no adjustment until
     * the Owner configures one from the settings view.
     *
     * @param branchId the Branch to seed configuration rows for
     */
    @Transactional
    public void seedForBranch(UUID branchId) {
        log.info("[INFO] [START] seedForBranch - branchId={}", branchId);
        for (PaymentType paymentType : PaymentType.values()) {
            BranchPaymentMethod branchPaymentMethod = BranchPaymentMethod.builder()
                    .branchId(branchId)
                    .paymentType(paymentType)
                    .percentage(BigDecimal.ZERO)
                    .isSurcharge(false)
                    .build();
            branchPaymentMethodRepository.save(branchPaymentMethod);
        }
        log.info("[INFO] [END] seedForBranch - branchId={}, seeded={}", branchId, PaymentType.values().length);
    }

    /**
     * Fetches every configuration row belonging to a Branch, optionally
     * filtered by its active flag.
     *
     * @param branchId   the Branch id to search by
     * @param activeOnly when non-null, filters to rows matching that active flag
     * @return the matching rows, possibly empty
     */
    @Transactional(readOnly = true)
    public List<BranchPaymentMethod> getByBranchId(UUID branchId, Boolean activeOnly) {
        log.info("[INFO] [START] getByBranchId - branchId={}, activeOnly={}", branchId, activeOnly);
        List<BranchPaymentMethod> results = activeOnly == null
                ? branchPaymentMethodRepository.findByBranchId(branchId)
                : branchPaymentMethodRepository.findByBranchIdAndActive(branchId, activeOnly);
        log.info("[INFO] [END] getByBranchId - branchId={}, count={}", branchId, results.size());
        return results;
    }

    /**
     * Changes the surcharge/discount percentage and direction for a single
     * payment method within a Branch.
     *
     * @param branchId    the Branch id to update within
     * @param paymentType the payment method to update
     * @param request     the new percentage and direction
     * @return the updated {@link BranchPaymentMethod}
     * @throws ResourceNotFoundException if no row exists for that Branch and payment method
     */
    @Transactional
    public BranchPaymentMethod update(UUID branchId, PaymentType paymentType, BranchPaymentMethodUpdateRequest request) {
        log.info("[INFO] [START] update - branchId={}, paymentType={}, percentage={}, isSurcharge={}",
                branchId, paymentType, request.percentage(), request.isSurcharge());
        BranchPaymentMethod branchPaymentMethod = loadByBranchIdAndPaymentType(branchId, paymentType);
        branchPaymentMethodMapper.updateEntityFromRequest(request, branchPaymentMethod);
        BranchPaymentMethod saved = branchPaymentMethodRepository.save(branchPaymentMethod);
        log.info("[INFO] [END] update - branchId={}, paymentType={}", branchId, paymentType);
        return saved;
    }

    /**
     * Enables or disables a payment method configuration at checkout. This is
     * the soft-delete mechanism for BranchPaymentMethod.
     *
     * @param branchId    the Branch id to update within
     * @param paymentType the payment method to update
     * @param request     the new active flag value
     * @return the updated {@link BranchPaymentMethod}
     * @throws ResourceNotFoundException if no row exists for that Branch and payment method
     */
    @Transactional
    public BranchPaymentMethod updateActive(UUID branchId, PaymentType paymentType, BranchPaymentMethodActiveUpdateRequest request) {
        log.info("[INFO] [START] updateActive - branchId={}, paymentType={}, requestedActive={}", branchId, paymentType, request.active());
        BranchPaymentMethod branchPaymentMethod = loadByBranchIdAndPaymentType(branchId, paymentType);
        Boolean previousActive = branchPaymentMethod.getActive();
        branchPaymentMethod.setActive(request.active());
        BranchPaymentMethod saved = branchPaymentMethodRepository.save(branchPaymentMethod);
        log.info("[INFO] [END] updateActive - branchId={}, paymentType={}, previousActive={}, newActive={}",
                branchId, paymentType, previousActive, saved.getActive());
        return saved;
    }

    /**
     * Loads the configuration row for a single payment method within a Branch.
     *
     * @param branchId    the Branch id to search by
     * @param paymentType the payment method to search by
     * @return the matching {@link BranchPaymentMethod}
     * @throws ResourceNotFoundException if no row exists for that Branch and payment method
     */
    private BranchPaymentMethod loadByBranchIdAndPaymentType(UUID branchId, PaymentType paymentType) {
        return branchPaymentMethodRepository.findByBranchIdAndPaymentType(branchId, paymentType)
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] loadByBranchIdAndPaymentType - not found, branchId={}, paymentType={}", branchId, paymentType);
                    return new ResourceNotFoundException("BranchPaymentMethod not found for branchId=" + branchId + ", paymentType=" + paymentType);
                });
    }
}
