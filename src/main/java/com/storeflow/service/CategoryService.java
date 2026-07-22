package com.storeflow.service;

import com.storeflow.dto.CategoryActiveUpdateRequest;
import com.storeflow.dto.CategoryCreateRequest;
import com.storeflow.dto.CategoryUpdateRequest;
import com.storeflow.exception.BusinessRuleViolationException;
import com.storeflow.exception.DuplicateResourceException;
import com.storeflow.exception.ResourceNotFoundException;
import com.storeflow.mapper.CategoryMapper;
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

import java.util.List;
import java.util.UUID;

/**
 * Business logic for {@link Category}: creation under a Branch, listing,
 * renaming, and enabling/disabling.
 * <p>
 * Every Branch always has exactly one permanent default Category named
 * "Sin etiqueta" ({@code isDefault=true}), seeded once by
 * {@link #seedDefaultForBranch(UUID)} — called by {@code BranchService} in
 * the same transaction as the Branch itself, mirroring how
 * {@link BranchPaymentMethodService} seeds its own per-Branch rows. The
 * default Category can never be renamed or disabled, and it exists so a
 * Product is never left unable to be saved: whenever any other Category is
 * disabled, every Product under it is automatically reassigned to the
 * Branch's default Category in the same transaction.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryService {

    /**
     * Display name of the permanent default Category seeded for every Branch.
     */
    public static final String DEFAULT_CATEGORY_NAME = "Sin etiqueta";

    private final CategoryRepository categoryRepository;
    private final BranchRepository branchRepository;
    private final ProductRepository productRepository;
    private final CategoryMapper categoryMapper;

    /**
     * Seeds the permanent "Sin etiqueta" default Category for a newly created
     * Branch, mirroring {@link BranchPaymentMethodService#seedForBranch(UUID)}.
     * Called once by {@code BranchService#create} in the same transaction as
     * the Branch itself — there is no create/delete endpoint for this row
     * afterward.
     *
     * @param branchId the Branch to seed the default Category for
     */
    @Transactional
    public void seedDefaultForBranch(UUID branchId) {
        log.info("[INFO] [START] seedDefaultForBranch - branchId={}", branchId);
        Category defaultCategory = Category.builder()
                .branchId(branchId)
                .name(DEFAULT_CATEGORY_NAME)
                .active(true)
                .isDefault(true)
                .build();
        Category saved = categoryRepository.save(defaultCategory);
        log.info("[INFO] [END] seedDefaultForBranch - branchId={}, id={}", branchId, saved.getId());
    }

    /**
     * Creates a new Category under a Branch, after verifying the Branch is
     * {@code ACTIVE} and the requested name is not already in use within it.
     *
     * @param branchId the Branch to create the Category under
     * @param request  the Category data to persist
     * @return the persisted {@link Category}
     * @throws ResourceNotFoundException      if no Branch exists with that id
     * @throws BusinessRuleViolationException if the Branch is not {@code ACTIVE}
     * @throws DuplicateResourceException     if the name is already used within the Branch
     */
    @Transactional
    public Category create(UUID branchId, CategoryCreateRequest request) {
        log.info("[INFO] [START] create - branchId={}, name={}", branchId, request.name());
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] create - branch not found, branchId={}", branchId);
                    return new ResourceNotFoundException("Branch not found: " + branchId);
                });
        if (branch.getStatus() != BranchStatus.ACTIVE) {
            log.error("[ERROR] [FAIL] create - branch not ACTIVE, branchId={}, status={}", branchId, branch.getStatus());
            throw new BusinessRuleViolationException("Cannot create a category under a branch with status " + branch.getStatus());
        }
        if (categoryRepository.existsByBranchIdAndName(branchId, request.name())) {
            log.error("[ERROR] [FAIL] create - duplicate name={} for branchId={}", request.name(), branchId);
            throw new DuplicateResourceException("A category already exists with name=" + request.name());
        }

        Category category = categoryMapper.toEntity(request);
        category.setBranchId(branchId);
        Category saved = categoryRepository.save(category);
        log.info("[INFO] [END] create - id={}, branchId={}", saved.getId(), branchId);
        return saved;
    }

    /**
     * Fetches every Category belonging to a Branch, optionally filtered by its
     * active flag.
     *
     * @param branchId   the Branch id to search by
     * @param activeOnly when non-null, filters to Categories matching that active flag
     * @return the matching Categories, possibly empty
     */
    @Transactional(readOnly = true)
    public List<Category> getByBranchId(UUID branchId, Boolean activeOnly) {
        log.info("[INFO] [START] getByBranchId - branchId={}, activeOnly={}", branchId, activeOnly);
        List<Category> categories = activeOnly == null
                ? categoryRepository.findByBranchId(branchId)
                : categoryRepository.findByBranchIdAndActive(branchId, activeOnly);
        log.info("[INFO] [END] getByBranchId - branchId={}, count={}", branchId, categories.size());
        return categories;
    }

    /**
     * Fetches a Category by id, after verifying the caller is allowed to see
     * it — SUPER_ADMIN, or an OWNER/EMPLOYEE of that Category's own Branch.
     *
     * @param id the Category id to look up
     * @return the matching {@link Category}
     * @throws ResourceNotFoundException if no Category exists with that id
     * @throws AccessDeniedException     if the caller is not allowed to access it
     */
    @Transactional(readOnly = true)
    public Category getById(UUID id) {
        log.info("[INFO] [START] getById - id={}", id);
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] getById - category not found, id={}", id);
                    return new ResourceNotFoundException("Category not found: " + id);
                });
        assertCanAccess(category);
        log.info("[INFO] [END] getById - id={}, active={}", id, category.getActive());
        return category;
    }

    /**
     * Renames an existing Category, after verifying the new name is not
     * already in use by another Category within the same Branch. The
     * permanent default Category ("Sin etiqueta") can never be renamed.
     *
     * @param id      the Category id to update
     * @param request the new name
     * @return the updated {@link Category}
     * @throws ResourceNotFoundException      if no Category exists with that id
     * @throws AccessDeniedException          if the caller is not allowed to update it
     * @throws DuplicateResourceException     if the new name is already used within the Branch
     * @throws BusinessRuleViolationException if the Category is the Branch's permanent default
     */
    @Transactional
    public Category update(UUID id, CategoryUpdateRequest request) {
        log.info("[INFO] [START] update - id={}", id);
        Category category = getById(id);
        if (Boolean.TRUE.equals(category.getIsDefault())) {
            log.error("[ERROR] [FAIL] update - cannot rename the default category, id={}", id);
            throw new BusinessRuleViolationException("The default category cannot be renamed: " + id);
        }
        if (!category.getName().equals(request.name()) && categoryRepository.existsByBranchIdAndName(category.getBranchId(), request.name())) {
            log.error("[ERROR] [FAIL] update - duplicate name={} for branchId={}", request.name(), category.getBranchId());
            throw new DuplicateResourceException("A category already exists with name=" + request.name());
        }
        categoryMapper.updateEntityFromRequest(request, category);
        Category saved = categoryRepository.save(category);
        log.info("[INFO] [END] update - id={}", id);
        return saved;
    }

    /**
     * Enables or disables a Category's availability for assignment to
     * Products. This is the soft-delete mechanism for Categories. The
     * permanent default Category ("Sin etiqueta") can never be disabled,
     * since it is the fallback every other Category's Products land on.
     * <p>
     * When a non-default Category is disabled, every Product currently
     * assigned to it is reassigned, in the same transaction, to the Branch's
     * default Category — otherwise those Products would become permanently
     * unsavable, since {@code ProductService} refuses to assign a Product to
     * a disabled Category.
     *
     * @param id      the Category id to update
     * @param request the new active flag value
     * @return the updated {@link Category}
     * @throws ResourceNotFoundException      if no Category exists with that id
     * @throws AccessDeniedException          if the caller is not allowed to update it
     * @throws BusinessRuleViolationException if the Category is the Branch's permanent default
     */
    @Transactional
    public Category updateActive(UUID id, CategoryActiveUpdateRequest request) {
        log.info("[INFO] [START] updateActive - id={}, requestedActive={}", id, request.active());
        Category category = getById(id);
        if (Boolean.TRUE.equals(category.getIsDefault())) {
            log.error("[ERROR] [FAIL] updateActive - cannot disable the default category, id={}", id);
            throw new BusinessRuleViolationException("The default category cannot be disabled: " + id);
        }
        Boolean previousActive = category.getActive();
        category.setActive(request.active());
        Category saved = categoryRepository.save(category);

        if (Boolean.TRUE.equals(previousActive) && !Boolean.TRUE.equals(saved.getActive())) {
            reassignProductsToDefault(saved);
        }

        log.info("[INFO] [END] updateActive - id={}, previousActive={}, newActive={}", id, previousActive, saved.getActive());
        return saved;
    }

    /**
     * Moves every Product currently under a just-disabled Category to the
     * Branch's permanent default Category, so none of them are left pointing
     * at a Category they can no longer be saved against.
     *
     * @param disabledCategory the Category that was just disabled
     * @throws ResourceNotFoundException if the Branch's default Category has not been seeded
     */
    private void reassignProductsToDefault(Category disabledCategory) {
        Category defaultCategory = categoryRepository.findByBranchIdAndIsDefaultTrue(disabledCategory.getBranchId())
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] reassignProductsToDefault - default category not seeded, branchId={}", disabledCategory.getBranchId());
                    return new ResourceNotFoundException("Default category not found for branch: " + disabledCategory.getBranchId());
                });
        List<Product> affectedProducts = productRepository.findByCategoryId(disabledCategory.getId());
        affectedProducts.forEach(product -> product.setCategoryId(defaultCategory.getId()));
        productRepository.saveAll(affectedProducts);
        log.info("[INFO] reassignProductsToDefault - categoryId={}, reassignedCount={}, defaultCategoryId={}",
                disabledCategory.getId(), affectedProducts.size(), defaultCategory.getId());
    }

    /**
     * Verifies the caller is allowed to access the given Category: SUPER_ADMIN
     * always, or an OWNER/EMPLOYEE only for Categories in their own Branch.
     * This check exists because a URL like {@code /api/categories/{id}}
     * carries no branch information to verify against until the entity is
     * actually loaded.
     *
     * @param category the loaded entity to check access against
     * @throws AccessDeniedException if the caller does not satisfy any of the above
     */
    private void assertCanAccess(Category category) {
        AuthenticatedUser current = SecurityUtils.currentUser();
        boolean allowed = current.role() == Role.SUPER_ADMIN || category.getBranchId().equals(current.branchId());
        if (!allowed) {
            log.warn("[WARN] [ACCESS_DENIED] category id={} not accessible by role={}, callerBranchId={}",
                    category.getId(), current.role(), current.branchId());
            throw new AccessDeniedException("Not authorized to access this category");
        }
    }
}
