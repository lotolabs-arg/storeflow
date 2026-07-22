package com.storeflow.repository;

import com.storeflow.model.Branch;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence gateway for {@link Branch}. Branch is the tenant root, so — unlike
 * every other repository in the system — its queries are intentionally NOT scoped
 * by {@code branchId}.
 */
public interface BranchRepository extends JpaRepository<Branch, UUID> {

    /**
     * Finds every branch grouped under the same owner CUIL. Used for bulk
     * SUPER_ADMIN operations, such as suspending every branch of a given owner.
     *
     * @param ownerCUIL the owner CUIL to search by
     * @return all branches owned by {@code ownerCUIL}, possibly empty
     */
    List<Branch> findByOwnerCUIL(String ownerCUIL);

    /**
     * Finds every branch in the system, for the SUPER_ADMIN platform-wide
     * listing. There is no pagination yet — acceptable for the expected
     * branch count of a single-tenant-per-store MVP, revisit if that changes.
     *
     * @param sort how to order the result
     * @return every branch, sorted as requested
     */
    List<Branch> findAll(Sort sort);

    /**
     * Finds the branch (if any) already using the given
     * {@code (ownerCUIL, fiscalAddress)} pair, ahead of attempting an insert.
     * A full entity (not just a boolean) is returned so the caller can decide
     * whether the conflicting branch's {@code status} still makes this a real
     * conflict — see {@code BranchService#create}.
     *
     * @param ownerCUIL     the owner CUIL to check
     * @param fiscalAddress the fiscal address to check
     * @return the conflicting branch, if any
     */
    Optional<Branch> findByOwnerCUILAndFiscalAddress(String ownerCUIL, String fiscalAddress);
}
