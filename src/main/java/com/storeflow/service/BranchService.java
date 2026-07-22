package com.storeflow.service;

import com.storeflow.dto.BranchRequest;
import com.storeflow.dto.BranchStatusUpdateRequest;
import com.storeflow.exception.DuplicateResourceException;
import com.storeflow.exception.ResourceNotFoundException;
import com.storeflow.mapper.BranchMapper;
import com.storeflow.mapper.OwnerMapper;
import com.storeflow.model.Branch;
import com.storeflow.model.BranchStatus;
import com.storeflow.model.Owner;
import com.storeflow.repository.BranchRepository;
import com.storeflow.repository.OwnerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Business logic for {@link Branch}, the tenant root entity, together with the
 * {@link Owner} that always exists alongside it.
 * <p>
 * Unlike every other service in the system, methods here are NOT scoped by
 * {@code branchId} — Branch itself is what defines a tenant.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BranchService {

    private final BranchRepository branchRepository;
    private final OwnerRepository ownerRepository;
    private final BranchMapper branchMapper;
    private final OwnerMapper ownerMapper;
    private final PasswordEncoder passwordEncoder;
    private final BranchPaymentMethodService branchPaymentMethodService;
    private final CategoryService categoryService;

    /**
     * A Branch and its Owner, always fetched and returned together since a
     * Branch never exists without exactly one Owner.
     *
     * @param branch the Branch entity
     * @param owner  the Branch's principal user
     */
    public record BranchWithOwner(Branch branch, Owner owner) {
    }

    /**
     * Creates a new Branch together with its Owner, its default
     * {@link com.storeflow.model.BranchPaymentMethod} configuration (one row
     * per payment method, seeded by {@link BranchPaymentMethodService}), and
     * its permanent default {@link com.storeflow.model.Category} ("Sin
     * etiqueta", seeded by {@link CategoryService#seedDefaultForBranch(UUID)}),
     * all in a single transaction, after verifying neither the
     * {@code (ownerCUIL, fiscalAddress)} pair nor the Owner's email are
     * already in use by a still-relevant Branch.
     * <p>
     * A conflicting Branch whose {@code status} is {@link BranchStatus#CLOSED}
     * (a terminal state — the business permanently shut down) does NOT block
     * reuse: the CUIL+address pair, and the owner email, both become free
     * again once the prior Branch is closed for good. {@link BranchStatus#SUSPENDED}
     * still blocks, since that Branch may reopen later.
     *
     * @param request the branch and nested owner data to persist
     * @return the persisted {@link Branch} and {@link Owner}
     * @throws DuplicateResourceException if the branch pair or the owner email is already used by a non-CLOSED branch/owner
     */
    @Transactional
    public BranchWithOwner create(BranchRequest request) {
        log.info("[INFO] [START] create - ownerCUIL={}, fiscalAddress={}, ownerEmail={}",
                request.ownerCUIL(), request.fiscalAddress(), request.owner().email());

        Optional<Branch> conflictingBranch = branchRepository.findByOwnerCUILAndFiscalAddress(request.ownerCUIL(), request.fiscalAddress());
        if (conflictingBranch.isPresent() && conflictingBranch.get().getStatus() != BranchStatus.CLOSED) {
            log.error("[ERROR] [FAIL] create - duplicate branch for ownerCUIL={}, fiscalAddress={}, conflictingStatus={}",
                    request.ownerCUIL(), request.fiscalAddress(), conflictingBranch.get().getStatus());
            throw new DuplicateResourceException(
                    "A branch already exists for ownerCUIL=%s and fiscalAddress=%s".formatted(request.ownerCUIL(), request.fiscalAddress())
            );
        }

        Optional<Owner> conflictingOwner = ownerRepository.findByEmail(request.owner().email());
        if (conflictingOwner.isPresent() && !isUnderClosedBranch(conflictingOwner.get())) {
            log.error("[ERROR] [FAIL] create - duplicate owner email={}", request.owner().email());
            throw new DuplicateResourceException("An owner already exists with email=" + request.owner().email());
        }

        Branch branch = branchMapper.toEntity(request);
        Branch savedBranch = branchRepository.save(branch);

        Owner owner = ownerMapper.toEntity(request.owner());
        owner.setBranchId(savedBranch.getId());
        owner.setPassword(passwordEncoder.encode(request.owner().password()));
        Owner savedOwner = ownerRepository.save(owner);

        branchPaymentMethodService.seedForBranch(savedBranch.getId());
        categoryService.seedDefaultForBranch(savedBranch.getId());

        log.info("[INFO] [END] create - branchId={}, ownerId={}", savedBranch.getId(), savedOwner.getId());
        return new BranchWithOwner(savedBranch, savedOwner);
    }

    /**
     * Fetches a branch and its owner by branch id.
     *
     * @param id the branch id to look up
     * @return the matching {@link BranchWithOwner}
     * @throws ResourceNotFoundException if no branch (or its owner) exists with that id
     */
    @Transactional(readOnly = true)
    public BranchWithOwner getById(UUID id) {
        log.info("[INFO] [START] getById - id={}", id);
        Branch branch = branchRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] getById - branch not found, id={}", id);
                    return new ResourceNotFoundException("Branch not found: " + id);
                });
        Owner owner = findOwnerOf(branch);
        log.info("[INFO] [END] getById - id={}, status={}", id, branch.getStatus());
        return new BranchWithOwner(branch, owner);
    }

    /**
     * Fetches every branch owned by the given CUIL, together with each one's owner.
     *
     * @param ownerCUIL the owner CUIL to search by
     * @return the matching branches, possibly empty
     */
    @Transactional(readOnly = true)
    public List<BranchWithOwner> getByOwnerCUIL(String ownerCUIL) {
        log.info("[INFO] [START] getByOwnerCUIL - ownerCUIL={}", ownerCUIL);
        List<BranchWithOwner> results = branchRepository.findByOwnerCUIL(ownerCUIL).stream()
                .map(branch -> new BranchWithOwner(branch, findOwnerOf(branch)))
                .toList();
        log.info("[INFO] [END] getByOwnerCUIL - ownerCUIL={}, count={}", ownerCUIL, results.size());
        return results;
    }

    /**
     * Fetches every branch in the system, together with each one's owner,
     * sorted alphabetically by branch name. SUPER_ADMIN platform-wide listing —
     * see {@code BranchController#list}.
     *
     * @return every branch, possibly empty
     */
    @Transactional(readOnly = true)
    public List<BranchWithOwner> getAll() {
        log.info("[INFO] [START] getAll");
        List<BranchWithOwner> results = branchRepository.findAll(Sort.by(Sort.Direction.ASC, "branchName")).stream()
                .map(branch -> new BranchWithOwner(branch, findOwnerOf(branch)))
                .toList();
        log.info("[INFO] [END] getAll - count={}", results.size());
        return results;
    }

    /**
     * Applies a full update of a branch's editable fields and its owner's
     * profile fields (fullName, email, telephoneNumber). The owner's password
     * is never touched here — see the dedicated password endpoints. Same
     * {@link BranchStatus#CLOSED}-frees-the-email rule as {@link #create}.
     *
     * @param id      the branch id to update
     * @param request the new field values
     * @return the updated {@link BranchWithOwner}
     * @throws ResourceNotFoundException  if no branch exists with that id
     * @throws DuplicateResourceException if the new owner email is already used by another owner not under a CLOSED branch
     */
    @Transactional
    public BranchWithOwner update(UUID id, BranchRequest request) {
        log.info("[INFO] [START] update - id={}", id);
        BranchWithOwner current = getById(id);

        branchMapper.updateEntityFromRequest(request, current.branch());
        Branch savedBranch = branchRepository.save(current.branch());

        Owner owner = current.owner();
        if (!owner.getEmail().equals(request.owner().email())) {
            Optional<Owner> conflictingOwner = ownerRepository.findByEmail(request.owner().email());
            if (conflictingOwner.isPresent() && !isUnderClosedBranch(conflictingOwner.get())) {
                log.error("[ERROR] [FAIL] update - duplicate owner email={}", request.owner().email());
                throw new DuplicateResourceException("An owner already exists with email=" + request.owner().email());
            }
        }
        ownerMapper.updateProfileFromRequest(request.owner(), owner);
        Owner savedOwner = ownerRepository.save(owner);

        log.info("[INFO] [END] update - id={}, status={}", id, savedBranch.getStatus());
        return new BranchWithOwner(savedBranch, savedOwner);
    }

    /**
     * Transitions a branch to a new {@link BranchStatus}, logging both the
     * previous and new state for traceability.
     *
     * @param id      the branch id to update
     * @param request the requested status transition
     * @return the updated {@link BranchWithOwner}
     * @throws ResourceNotFoundException if no branch exists with that id
     */
    @Transactional
    public BranchWithOwner updateStatus(UUID id, BranchStatusUpdateRequest request) {
        log.info("[INFO] [START] updateStatus - id={}, requestedStatus={}", id, request.status());
        BranchWithOwner current = getById(id);
        BranchStatus previousStatus = current.branch().getStatus();
        current.branch().setStatus(request.status());
        Branch savedBranch = branchRepository.save(current.branch());
        log.info("[INFO] [END] updateStatus - id={}, previousStatus={}, newStatus={}", id, previousStatus, savedBranch.getStatus());
        return new BranchWithOwner(savedBranch, current.owner());
    }

    /**
     * Looks up the single Owner belonging to a Branch. Since Branch and Owner
     * are always created together, a missing Owner indicates data corruption
     * rather than a normal not-found case.
     *
     * @param branch the branch whose owner to fetch
     * @return the matching {@link Owner}
     * @throws ResourceNotFoundException if no Owner exists for that branch
     */
    private Owner findOwnerOf(Branch branch) {
        return ownerRepository.findByBranchId(branch.getId())
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] findOwnerOf - no owner found for branchId={}", branch.getId());
                    return new ResourceNotFoundException("Owner not found for branch: " + branch.getId());
                });
    }

    /**
     * Checks whether an Owner's Branch is {@link BranchStatus#CLOSED} — the
     * condition that frees up their email for reuse by a new Branch/Owner
     * (see {@link #create} and {@link #update}). A Branch that cannot be
     * found is treated as NOT closed, erring on the side of blocking reuse
     * rather than silently allowing a collision.
     *
     * @param owner the Owner to check
     * @return {@code true} if the Owner's Branch exists and is {@code CLOSED}
     */
    private boolean isUnderClosedBranch(Owner owner) {
        return branchRepository.findById(owner.getBranchId())
                .map(branch -> branch.getStatus() == BranchStatus.CLOSED)
                .orElse(false);
    }
}
