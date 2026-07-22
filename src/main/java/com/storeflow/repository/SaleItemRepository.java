package com.storeflow.repository;

import com.storeflow.model.SaleItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * Persistence gateway for {@link SaleItem}.
 */
public interface SaleItemRepository extends JpaRepository<SaleItem, UUID> {

    /**
     * Finds every line item belonging to a Sale.
     *
     * @param saleId the Sale id to search by
     * @return the matching SaleItems, possibly empty
     */
    List<SaleItem> findBySaleId(UUID saleId);
}
