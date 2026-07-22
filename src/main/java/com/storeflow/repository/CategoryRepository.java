package com.storeflow.repository;

import com.storeflow.model.Category;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence gateway for {@link Category}.
 */
public interface CategoryRepository extends JpaRepository<Category, UUID> {

    /**
     * Finds every Category belonging to a Branch, active or not.
     *
     * @param branchId the branch id to search by
     * @return the matching Categories, possibly empty
     */
    List<Category> findByBranchId(UUID branchId);

    /**
     * Finds every Category belonging to a Branch filtered by its active flag.
     *
     * @param branchId the branch id to search by
     * @param active   the active flag to filter by
     * @return the matching Categories, possibly empty
     */
    List<Category> findByBranchIdAndActive(UUID branchId, Boolean active);

    /**
     * Checks the {@code (branchId, name)} uniqueness rule at the application
     * layer, ahead of attempting an insert.
     *
     * @param branchId the branch id to check
     * @param name     the category name to check
     * @return {@code true} if a Category already exists for that combination
     */
    boolean existsByBranchIdAndName(UUID branchId, String name);

    /**
     * Finds the single permanent "Sin etiqueta" default Category for a
     * Branch, seeded once by {@code CategoryService#seedDefaultForBranch}.
     *
     * @param branchId the branch id to search by
     * @return the Branch's default Category, if it has been seeded
     */
    Optional<Category> findByBranchIdAndIsDefaultTrue(UUID branchId);
}
