package com.storeflow.repository;

import com.storeflow.model.ClientAccountPayment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * Persistence gateway for {@link ClientAccountPayment}.
 */
public interface ClientAccountPaymentRepository extends JpaRepository<ClientAccountPayment, UUID> {

    /**
     * Finds every running-tab payment made by a Client, most recent first.
     *
     * @param clientId the Client id to search by
     * @return the matching payments, most recent first, possibly empty
     */
    List<ClientAccountPayment> findByClientIdOrderByPaidAtDesc(UUID clientId);
}
