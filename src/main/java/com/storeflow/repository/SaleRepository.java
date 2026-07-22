package com.storeflow.repository;

import com.storeflow.model.Sale;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * Persistence gateway for {@link Sale}.
 */
public interface SaleRepository extends JpaRepository<Sale, UUID> {

    /**
     * Finds every Sale belonging to a Branch. Further filtering (by seller,
     * status, date range) is applied in the service layer.
     *
     * @param branchId the branch id to search by
     * @return the matching Sales, possibly empty
     */
    List<Sale> findByBranchId(UUID branchId);
}
