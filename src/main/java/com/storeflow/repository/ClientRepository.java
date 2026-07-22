package com.storeflow.repository;

import com.storeflow.model.Client;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence gateway for {@link Client}.
 */
public interface ClientRepository extends JpaRepository<Client, UUID> {

    /**
     * Finds the Client with the given WhatsApp number within a Branch, if
     * any. This is the unification lookup used by the lazy-creation flow.
     *
     * @param branchId       the branch id to search by
     * @param whatsappNumber the WhatsApp number to search by
     * @return the matching Client, if present
     */
    Optional<Client> findByBranchIdAndWhatsappNumber(UUID branchId, String whatsappNumber);

    /**
     * Finds every Client belonging to a Branch. Search/hasCurrentAccount
     * filtering is applied in the service layer.
     *
     * @param branchId the branch id to search by
     * @return the matching Clients, possibly empty
     */
    List<Client> findByBranchId(UUID branchId);

    /**
     * Checks the {@code (branchId, clientDNI)} uniqueness rule at the
     * application layer, ahead of attempting an insert or update.
     *
     * @param branchId  the branch id to check
     * @param clientDNI the national ID number to check
     * @return {@code true} if a Client already exists for that combination
     */
    boolean existsByBranchIdAndClientDNI(UUID branchId, String clientDNI);
}
