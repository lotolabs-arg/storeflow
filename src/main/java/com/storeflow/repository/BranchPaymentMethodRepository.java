package com.storeflow.repository;

import com.storeflow.model.BranchPaymentMethod;
import com.storeflow.model.PaymentType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence gateway for {@link BranchPaymentMethod}.
 */
public interface BranchPaymentMethodRepository extends JpaRepository<BranchPaymentMethod, UUID> {

    /**
     * Finds every configuration row belonging to a Branch, active or not.
     *
     * @param branchId the branch id to search by
     * @return the matching rows, possibly empty
     */
    List<BranchPaymentMethod> findByBranchId(UUID branchId);

    /**
     * Finds every configuration row belonging to a Branch filtered by its
     * active flag.
     *
     * @param branchId the branch id to search by
     * @param active   the active flag to filter by
     * @return the matching rows, possibly empty
     */
    List<BranchPaymentMethod> findByBranchIdAndActive(UUID branchId, Boolean active);

    /**
     * Finds the configuration row for a single payment method within a Branch.
     *
     * @param branchId    the branch id to search by
     * @param paymentType the payment method to search by
     * @return the matching row, if present
     */
    Optional<BranchPaymentMethod> findByBranchIdAndPaymentType(UUID branchId, PaymentType paymentType);
}
