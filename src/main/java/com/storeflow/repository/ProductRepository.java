package com.storeflow.repository;

import com.storeflow.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence gateway for {@link Product}.
 */
public interface ProductRepository extends JpaRepository<Product, UUID> {

    /**
     * Finds every Product belonging to a Branch. Search/category/active
     * filtering is applied in the service layer, since a small local store's
     * catalog is expected to be small enough that in-memory filtering is fine.
     *
     * @param branchId the branch id to search by
     * @return the matching Products, possibly empty
     */
    List<Product> findByBranchId(UUID branchId);

    /**
     * Finds the Product with the given barcode within a Branch, if any.
     *
     * @param branchId the branch id to search by
     * @param barcode  the barcode to search by
     * @return the matching Product, if present
     */
    Optional<Product> findByBranchIdAndBarcode(UUID branchId, String barcode);

    /**
     * Checks the {@code (branchId, barcode)} uniqueness rule at the
     * application layer, ahead of attempting an insert or update.
     *
     * @param branchId the branch id to check
     * @param barcode  the barcode to check
     * @return {@code true} if a Product already exists for that combination
     */
    boolean existsByBranchIdAndBarcode(UUID branchId, String barcode);

    /**
     * Finds every Product currently assigned to a Category. Used when a
     * Category is disabled, to reassign each of its Products to the Branch's
     * default "Sin etiqueta" Category — see
     * {@code CategoryService#updateActive}.
     *
     * @param categoryId the Category id to search by
     * @return the matching Products, possibly empty
     */
    List<Product> findByCategoryId(UUID categoryId);
}
