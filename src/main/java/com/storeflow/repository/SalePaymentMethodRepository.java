package com.storeflow.repository;

import com.storeflow.model.SalePaymentMethod;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * Persistence gateway for {@link SalePaymentMethod}.
 */
public interface SalePaymentMethodRepository extends JpaRepository<SalePaymentMethod, UUID> {

    /**
     * Finds every payment portion belonging to a Sale.
     *
     * @param saleId the Sale id to search by
     * @return the matching SalePaymentMethods, possibly empty
     */
    List<SalePaymentMethod> findBySaleId(UUID saleId);
}
