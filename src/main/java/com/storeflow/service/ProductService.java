package com.storeflow.service;

import com.storeflow.dto.ProductActiveUpdateRequest;
import com.storeflow.dto.ProductCreateRequest;
import com.storeflow.dto.ProductUpdateRequest;
import com.storeflow.exception.BusinessRuleViolationException;
import com.storeflow.exception.DuplicateResourceException;
import com.storeflow.exception.ResourceNotFoundException;
import com.storeflow.mapper.ProductMapper;
import com.storeflow.model.Branch;
import com.storeflow.model.BranchStatus;
import com.storeflow.model.Category;
import com.storeflow.model.Product;
import com.storeflow.repository.BranchRepository;
import com.storeflow.repository.CategoryRepository;
import com.storeflow.repository.ProductRepository;
import com.storeflow.security.AuthenticatedUser;
import com.storeflow.security.Role;
import com.storeflow.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Business logic for {@link Product}: creation with initial stock, catalog
 * lookups, a single unified edit covering catalog fields, cost, margin and
 * stock together, and enabling/disabling.
 * <p>
 * {@code salePrice} is always computed here from {@code cost} and
 * {@code profitMarginPercentage} — it is never accepted directly from a client.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final BranchRepository branchRepository;
    private final ProductMapper productMapper;

    /**
     * A Product and the Category it belongs to, always returned together so
     * API responses can include the Category's name without a second lookup.
     *
     * @param product  the Product entity
     * @param category the Product's Category
     */
    public record ProductWithCategory(Product product, Category category) {
    }

    /**
     * Creates a new Product under a Branch, together with its initial stock,
     * after verifying the Branch is {@code ACTIVE}, the Category exists,
     * belongs to the same Branch and is active, and the barcode (if any) is
     * not already in use within the Branch.
     *
     * @param branchId the Branch to create the Product under
     * @param request  the Product data to persist
     * @return the persisted {@link Product} and its {@link Category}
     * @throws ResourceNotFoundException      if no Branch or Category exists with the given ids
     * @throws BusinessRuleViolationException if the Branch is not {@code ACTIVE} or the Category is disabled
     * @throws DuplicateResourceException     if the barcode is already used within the Branch
     */
    @Transactional
    public ProductWithCategory create(UUID branchId, ProductCreateRequest request) {
        log.info("[INFO] [START] create - branchId={}, categoryId={}, name={}", branchId, request.categoryId(), request.name());
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] create - branch not found, branchId={}", branchId);
                    return new ResourceNotFoundException("Branch not found: " + branchId);
                });
        if (branch.getStatus() != BranchStatus.ACTIVE) {
            log.error("[ERROR] [FAIL] create - branch not ACTIVE, branchId={}, status={}", branchId, branch.getStatus());
            throw new BusinessRuleViolationException("Cannot create a product under a branch with status " + branch.getStatus());
        }

        Category category = loadCategoryForBranch(request.categoryId(), branchId);

        if (StringUtils.hasText(request.barcode()) && productRepository.existsByBranchIdAndBarcode(branchId, request.barcode())) {
            log.error("[ERROR] [FAIL] create - duplicate barcode={} for branchId={}", request.barcode(), branchId);
            throw new DuplicateResourceException("A product already exists with barcode=" + request.barcode());
        }

        Product product = productMapper.toEntity(request);
        product.setBranchId(branchId);
        product.setSalePrice(computeSalePrice(request.cost(), request.profitMarginPercentage()));
        Product saved = productRepository.save(product);
        log.info("[INFO] [END] create - id={}, branchId={}, salePrice={}", saved.getId(), branchId, saved.getSalePrice());
        return new ProductWithCategory(saved, category);
    }

    /**
     * Fetches a Product by id, together with its Category, after verifying
     * the caller is allowed to see it — SUPER_ADMIN, or an OWNER/EMPLOYEE of
     * that Product's own Branch.
     *
     * @param id the Product id to look up
     * @return the matching {@link ProductWithCategory}
     * @throws ResourceNotFoundException if no Product exists with that id
     * @throws AccessDeniedException     if the caller is not allowed to access it
     */
    @Transactional(readOnly = true)
    public ProductWithCategory getById(UUID id) {
        log.info("[INFO] [START] getById - id={}", id);
        Product product = loadProduct(id);
        assertCanAccess(product);
        Category category = loadCategory(product.getCategoryId());
        log.info("[INFO] [END] getById - id={}, active={}", id, product.getActive());
        return new ProductWithCategory(product, category);
    }

    /**
     * Fetches every Product belonging to a Branch, together with each one's
     * Category, optionally filtered by a name/barcode search term, a
     * Category, its active flag, and/or whether it is currently below its
     * configured {@code minimumStock} threshold.
     *
     * @param branchId           the Branch id to search by
     * @param search             when non-blank, matches Products whose name or barcode contains it (case-insensitive)
     * @param categoryId         when non-null, filters to Products under that Category
     * @param active             when non-null, filters to Products matching that active flag
     * @param belowMinimumStock  when {@code true}, filters to Products with a configured (non-zero) {@code minimumStock} whose {@code inStock} is below it
     * @return the matching Products with their Categories, possibly empty
     */
    @Transactional(readOnly = true)
    public List<ProductWithCategory> getByBranchId(UUID branchId, String search, UUID categoryId, Boolean active, Boolean belowMinimumStock) {
        log.info("[INFO] [START] getByBranchId - branchId={}, search={}, categoryId={}, active={}, belowMinimumStock={}",
                branchId, search, categoryId, active, belowMinimumStock);
        String normalizedSearch = StringUtils.hasText(search) ? search.trim().toLowerCase() : null;

        List<Product> products = productRepository.findByBranchId(branchId).stream()
                .filter(product -> normalizedSearch == null
                        || product.getName().toLowerCase().contains(normalizedSearch)
                        || (product.getBarcode() != null && product.getBarcode().toLowerCase().contains(normalizedSearch)))
                .filter(product -> categoryId == null || categoryId.equals(product.getCategoryId()))
                .filter(product -> active == null || active.equals(product.getActive()))
                .filter(product -> !Boolean.TRUE.equals(belowMinimumStock)
                        || (product.getMinimumStock().compareTo(BigDecimal.ZERO) > 0 && product.getInStock().compareTo(product.getMinimumStock()) < 0))
                .toList();

        Map<UUID, Category> categoryCache = new HashMap<>();
        List<ProductWithCategory> results = products.stream()
                .map(product -> new ProductWithCategory(product, categoryCache.computeIfAbsent(product.getCategoryId(), this::loadCategory)))
                .toList();
        log.info("[INFO] [END] getByBranchId - branchId={}, count={}", branchId, results.size());
        return results;
    }

    /**
     * Fetches the Product with the given barcode within a Branch, together
     * with its Category. Used by the POS scanning flow for a fast lookup.
     *
     * @param branchId the Branch id to search by
     * @param barcode  the barcode to search by
     * @return the matching {@link ProductWithCategory}
     * @throws ResourceNotFoundException if no Product exists with that barcode in the Branch
     */
    @Transactional(readOnly = true)
    public ProductWithCategory getByBarcode(UUID branchId, String barcode) {
        log.info("[INFO] [START] getByBarcode - branchId={}, barcode={}", branchId, barcode);
        Product product = productRepository.findByBranchIdAndBarcode(branchId, barcode)
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] getByBarcode - not found, branchId={}, barcode={}", branchId, barcode);
                    return new ResourceNotFoundException("Product not found with barcode=" + barcode);
                });
        Category category = loadCategory(product.getCategoryId());
        log.info("[INFO] [END] getByBarcode - id={}, branchId={}", product.getId(), branchId);
        return new ProductWithCategory(product, category);
    }

    /**
     * Updates a Product from the single edit screen: catalog fields together
     * with cost, margin and stock, all in the same call — after verifying
     * the (possibly new) Category belongs to the same Branch and is active,
     * and that a changed barcode is not already in use by another Product
     * within the Branch. {@code salePrice} is recomputed from the (possibly
     * just-updated) {@code cost}/{@code profitMarginPercentage} after the
     * rest of the fields are copied. {@code inStock} is treated as the new
     * total stock — it overwrites the previous value rather than adding to it.
     *
     * @param id      the Product id to update
     * @param request the new field values
     * @return the updated {@link ProductWithCategory}
     * @throws ResourceNotFoundException      if no Product or Category exists with the given ids
     * @throws AccessDeniedException          if the caller is not allowed to update it
     * @throws BusinessRuleViolationException if the new Category is disabled
     * @throws DuplicateResourceException     if the new barcode is already used within the Branch
     */
    @Transactional
    public ProductWithCategory update(UUID id, ProductUpdateRequest request) {
        log.info("[INFO] [START] update - id={}", id);
        Product product = loadProduct(id);
        assertCanAccess(product);

        Category category = loadCategoryForBranch(request.categoryId(), product.getBranchId());

        if (StringUtils.hasText(request.barcode())
                && !request.barcode().equals(product.getBarcode())
                && productRepository.existsByBranchIdAndBarcode(product.getBranchId(), request.barcode())) {
            log.error("[ERROR] [FAIL] update - duplicate barcode={} for branchId={}", request.barcode(), product.getBranchId());
            throw new DuplicateResourceException("A product already exists with barcode=" + request.barcode());
        }

        productMapper.updateEntityFromRequest(request, product);
        product.setSalePrice(computeSalePrice(product.getCost(), product.getProfitMarginPercentage()));
        Product saved = productRepository.save(product);
        log.info("[INFO] [END] update - id={}, newSalePrice={}, newStock={}", id, saved.getSalePrice(), saved.getInStock());
        return new ProductWithCategory(saved, category);
    }

    /**
     * Enables or disables a Product's availability for sale. This is the
     * soft-delete mechanism for Products.
     *
     * @param id      the Product id to update
     * @param request the new active flag value
     * @return the updated {@link ProductWithCategory}
     * @throws ResourceNotFoundException if no Product exists with that id
     * @throws AccessDeniedException     if the caller is not allowed to update it
     */
    @Transactional
    public ProductWithCategory updateActive(UUID id, ProductActiveUpdateRequest request) {
        log.info("[INFO] [START] updateActive - id={}, requestedActive={}", id, request.active());
        Product product = loadProduct(id);
        assertCanAccess(product);
        Boolean previousActive = product.getActive();
        product.setActive(request.active());
        Product saved = productRepository.save(product);
        Category category = loadCategory(saved.getCategoryId());
        log.info("[INFO] [END] updateActive - id={}, previousActive={}, newActive={}", id, previousActive, saved.getActive());
        return new ProductWithCategory(saved, category);
    }

    /**
     * Computes the sale price from a cost and a profit margin percentage:
     * {@code cost + cost * (marginPercentage / 100)}, rounded to 2 decimal
     * places.
     *
     * @param cost                   the cost to apply the margin over
     * @param profitMarginPercentage the profit margin percentage to apply
     * @return the derived sale price
     */
    private BigDecimal computeSalePrice(BigDecimal cost, BigDecimal profitMarginPercentage) {
        BigDecimal marginFraction = profitMarginPercentage.divide(BigDecimal.valueOf(100), 10, RoundingMode.HALF_UP);
        return cost.add(cost.multiply(marginFraction)).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Loads a Product by id.
     *
     * @param id the Product id to look up
     * @return the matching {@link Product}
     * @throws ResourceNotFoundException if no Product exists with that id
     */
    private Product loadProduct(UUID id) {
        return productRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] loadProduct - product not found, id={}", id);
                    return new ResourceNotFoundException("Product not found: " + id);
                });
    }

    /**
     * Loads a Category by id.
     *
     * @param categoryId the Category id to look up
     * @return the matching {@link Category}
     * @throws ResourceNotFoundException if no Category exists with that id
     */
    private Category loadCategory(UUID categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] loadCategory - category not found, id={}", categoryId);
                    return new ResourceNotFoundException("Category not found: " + categoryId);
                });
    }

    /**
     * Loads a Category by id and verifies it belongs to the given Branch and
     * is active, since a Product must never be grouped under a disabled
     * Category or one from a different Branch.
     *
     * @param categoryId the Category id to look up
     * @param branchId   the Branch the Category must belong to
     * @return the matching, active {@link Category}
     * @throws ResourceNotFoundException      if no Category exists with that id in that Branch
     * @throws BusinessRuleViolationException if the Category is disabled
     */
    private Category loadCategoryForBranch(UUID categoryId, UUID branchId) {
        Category category = categoryRepository.findById(categoryId)
                .filter(found -> found.getBranchId().equals(branchId))
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] loadCategoryForBranch - category not found, categoryId={}, branchId={}", categoryId, branchId);
                    return new ResourceNotFoundException("Category not found in this branch: " + categoryId);
                });
        if (!Boolean.TRUE.equals(category.getActive())) {
            log.error("[ERROR] [FAIL] loadCategoryForBranch - category disabled, categoryId={}", categoryId);
            throw new BusinessRuleViolationException("Cannot assign a product to a disabled category: " + categoryId);
        }
        return category;
    }

    /**
     * Verifies the caller is allowed to access the given Product: SUPER_ADMIN
     * always, or an OWNER/EMPLOYEE only for Products in their own Branch.
     * This check exists because a URL like {@code /api/products/{id}} carries
     * no branch information to verify against until the entity is actually
     * loaded.
     *
     * @param product the loaded entity to check access against
     * @throws AccessDeniedException if the caller does not satisfy any of the above
     */
    private void assertCanAccess(Product product) {
        AuthenticatedUser current = SecurityUtils.currentUser();
        boolean allowed = current.role() == Role.SUPER_ADMIN || product.getBranchId().equals(current.branchId());
        if (!allowed) {
            log.warn("[WARN] [ACCESS_DENIED] product id={} not accessible by role={}, callerBranchId={}",
                    product.getId(), current.role(), current.branchId());
            throw new AccessDeniedException("Not authorized to access this product");
        }
    }
}
