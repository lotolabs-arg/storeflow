package com.storeflow.repository;

import com.storeflow.model.Owner;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Persistence gateway for {@link Owner}.
 */
public interface OwnerRepository extends JpaRepository<Owner, UUID> {

    /**
     * Finds the Owner logging in with the given email, if any.
     *
     * @param email the login email to search by
     * @return the matching Owner, if present
     */
    Optional<Owner> findByEmail(String email);

    /**
     * Finds the single Owner belonging to a Branch.
     *
     * @param branchId the branch id to search by
     * @return the matching Owner, if present
     */
    Optional<Owner> findByBranchId(UUID branchId);

    /**
     * Checks whether an Owner already uses the given email.
     *
     * @param email the login email to check
     * @return {@code true} if an Owner already exists with that email
     */
    boolean existsByEmail(String email);
}
