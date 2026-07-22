package com.storeflow.service;

import com.storeflow.dto.ClientAccountPaymentRequest;
import com.storeflow.dto.ClientAccountPaymentResponse;
import com.storeflow.dto.ClientFindOrCreateRequest;
import com.storeflow.dto.ClientUpdateRequest;
import com.storeflow.exception.BusinessRuleViolationException;
import com.storeflow.exception.DuplicateResourceException;
import com.storeflow.exception.ResourceNotFoundException;
import com.storeflow.mapper.ClientMapper;
import com.storeflow.model.Branch;
import com.storeflow.model.BranchPaymentMethod;
import com.storeflow.model.BranchStatus;
import com.storeflow.model.Client;
import com.storeflow.model.ClientAccountPayment;
import com.storeflow.model.PaymentType;
import com.storeflow.repository.BranchPaymentMethodRepository;
import com.storeflow.repository.BranchRepository;
import com.storeflow.repository.ClientAccountPaymentRepository;
import com.storeflow.repository.ClientRepository;
import com.storeflow.security.AuthenticatedUser;
import com.storeflow.security.Role;
import com.storeflow.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.UUID;

/**
 * Business logic for {@link Client}: lazy creation/unification at checkout,
 * listing for the debtors panel, lookup, profile/running-tab management, and
 * recording running-tab payoffs.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ClientService {

    private final ClientRepository clientRepository;
    private final BranchRepository branchRepository;
    private final ClientMapper clientMapper;
    private final ClientAccountPaymentRepository clientAccountPaymentRepository;
    private final BranchPaymentMethodRepository branchPaymentMethodRepository;

    /**
     * The outcome of a lazy find-or-create call, distinguishing whether an
     * existing Client was found or a new one had to be created — used by the
     * controller to answer {@code 200 OK} vs {@code 201 Created}.
     *
     * @param client  the resulting Client, found or newly created
     * @param created {@code true} if a new Client had to be created
     */
    public record FindOrCreateResult(Client client, boolean created) {
    }

    /**
     * Finds the Client with the given WhatsApp number within a Branch, or
     * creates a new, lightweight one if none exists yet — this Client is
     * never duplicated. If a matching Client already exists but is missing
     * {@code fullName}, it is filled in from this request; an existing
     * non-null {@code fullName} is never overwritten here.
     *
     * @param branchId the Branch to search/create under
     * @param request  the WhatsApp number and name captured at checkout
     * @return the resulting {@link Client}, tagged with whether it was newly created
     * @throws ResourceNotFoundException      if no Branch exists with that id
     * @throws BusinessRuleViolationException if the Branch is not {@code ACTIVE}
     */
    @Transactional
    public FindOrCreateResult findOrCreate(UUID branchId, ClientFindOrCreateRequest request) {
        log.info("[INFO] [START] findOrCreate - branchId={}, whatsappNumber={}", branchId, request.whatsappNumber());
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] findOrCreate - branch not found, branchId={}", branchId);
                    return new ResourceNotFoundException("Branch not found: " + branchId);
                });
        if (branch.getStatus() != BranchStatus.ACTIVE) {
            log.error("[ERROR] [FAIL] findOrCreate - branch not ACTIVE, branchId={}, status={}", branchId, branch.getStatus());
            throw new BusinessRuleViolationException("Cannot register a client under a branch with status " + branch.getStatus());
        }

        return clientRepository.findByBranchIdAndWhatsappNumber(branchId, request.whatsappNumber())
                .map(existing -> {
                    if (!StringUtils.hasText(existing.getFullName()) && StringUtils.hasText(request.fullName())) {
                        existing.setFullName(request.fullName());
                        existing = clientRepository.save(existing);
                        log.info("[INFO] [END] findOrCreate - id={}, branchId={}, found existing, filled missing fullName", existing.getId(), branchId);
                    } else {
                        log.info("[INFO] [END] findOrCreate - id={}, branchId={}, found existing", existing.getId(), branchId);
                    }
                    return new FindOrCreateResult(existing, false);
                })
                .orElseGet(() -> {
                    Client client = clientMapper.toEntity(request);
                    client.setBranchId(branchId);
                    Client saved = clientRepository.save(client);
                    log.info("[INFO] [END] findOrCreate - id={}, branchId={}, created new", saved.getId(), branchId);
                    return new FindOrCreateResult(saved, true);
                });
    }

    /**
     * Fetches every Client belonging to a Branch, optionally filtered by a
     * name/whatsapp/DNI search term and/or its running-tab eligibility —
     * used for the debtors panel.
     *
     * @param branchId          the Branch id to search by
     * @param search            when non-blank, matches Clients whose whatsappNumber, fullName or clientDNI contains it (case-insensitive)
     * @param hasCurrentAccount when non-null, filters to Clients matching that flag
     * @return the matching Clients, possibly empty
     */
    @Transactional(readOnly = true)
    public List<Client> getByBranchId(UUID branchId, String search, Boolean hasCurrentAccount) {
        log.info("[INFO] [START] getByBranchId - branchId={}, search={}, hasCurrentAccount={}", branchId, search, hasCurrentAccount);
        String normalizedSearch = StringUtils.hasText(search) ? search.trim().toLowerCase() : null;

        List<Client> clients = clientRepository.findByBranchId(branchId).stream()
                .filter(client -> normalizedSearch == null
                        || client.getWhatsappNumber().toLowerCase().contains(normalizedSearch)
                        || (client.getFullName() != null && client.getFullName().toLowerCase().contains(normalizedSearch))
                        || (client.getClientDNI() != null && client.getClientDNI().toLowerCase().contains(normalizedSearch)))
                .filter(client -> hasCurrentAccount == null || hasCurrentAccount.equals(client.getHasCurrentAccount()))
                .toList();
        log.info("[INFO] [END] getByBranchId - branchId={}, count={}", branchId, clients.size());
        return clients;
    }

    /**
     * Fetches a Client by id, after verifying the caller is allowed to see
     * it — SUPER_ADMIN, or the OWNER of that Client's own Branch. Unlike
     * {@link #update}, EMPLOYEE is not allowed here, matching the debtors
     * panel restriction in the roles matrix.
     *
     * @param id the Client id to look up
     * @return the matching {@link Client}
     * @throws ResourceNotFoundException if no Client exists with that id
     * @throws AccessDeniedException     if the caller is not allowed to view it
     */
    @Transactional(readOnly = true)
    public Client getById(UUID id) {
        log.info("[INFO] [START] getById - id={}", id);
        Client client = loadClient(id);
        assertCanView(client);
        log.info("[INFO] [END] getById - id={}", id);
        return client;
    }

    /**
     * Completes a Client's profile and manages its running-tab eligibility.
     * Any of the three roles may call this — the cashier at the counter is
     * expected to be the one filling this in. Does not touch
     * {@code whatsappNumber} or {@code currentAccountAmount}.
     *
     * @param id      the Client id to update
     * @param request the new field values
     * @return the updated {@link Client}
     * @throws ResourceNotFoundException      if no Client exists with that id
     * @throws AccessDeniedException          if the caller is not allowed to update it
     * @throws DuplicateResourceException     if the new clientDNI is already used within the Branch
     * @throws BusinessRuleViolationException if {@code hasCurrentAccount} is {@code true} but {@code clientDNI} is blank
     */
    @Transactional
    public Client update(UUID id, ClientUpdateRequest request) {
        log.info("[INFO] [START] update - id={}", id);
        Client client = loadClient(id);
        assertCanEdit(client);

        if (Boolean.TRUE.equals(request.hasCurrentAccount()) && !StringUtils.hasText(request.clientDNI())) {
            log.error("[ERROR] [FAIL] update - hasCurrentAccount=true without a clientDNI, id={}", id);
            throw new BusinessRuleViolationException("clientDNI is required to enable a running tab (hasCurrentAccount)");
        }

        if (StringUtils.hasText(request.clientDNI())
                && !request.clientDNI().equals(client.getClientDNI())
                && clientRepository.existsByBranchIdAndClientDNI(client.getBranchId(), request.clientDNI())) {
            log.error("[ERROR] [FAIL] update - duplicate clientDNI={} for branchId={}", request.clientDNI(), client.getBranchId());
            throw new DuplicateResourceException("A client already exists with clientDNI=" + request.clientDNI());
        }

        clientMapper.updateEntityFromRequest(request, client);
        Client saved = clientRepository.save(client);
        log.info("[INFO] [END] update - id={}, hasCurrentAccount={}", id, saved.getHasCurrentAccount());
        return saved;
    }

    /**
     * Records a Client's payment against their running-tab balance, then
     * decreases {@code currentAccountAmount} by that amount. Any OWNER or
     * EMPLOYEE of the Client's Branch may call this — same access rule as
     * {@link #update}, since this is also a routine counter action, not an
     * administrative one.
     *
     * @param clientId the Client paying down their tab
     * @param request  the amount paid and how it was collected
     * @return the recorded {@link ClientAccountPaymentResponse}, including the resulting balance
     * @throws ResourceNotFoundException      if no Client exists with that id, or the BranchPaymentMethod does not exist in the Client's Branch
     * @throws AccessDeniedException          if the caller is not allowed to act on this Client
     * @throws BusinessRuleViolationException if {@code amount} exceeds the Client's current balance, or the chosen payment method is disabled or is CURRENT_ACCOUNT itself
     */
    @Transactional
    public ClientAccountPaymentResponse payDownAccount(UUID clientId, ClientAccountPaymentRequest request) {
        log.info("[INFO] [START] payDownAccount - clientId={}, amount={}", clientId, request.amount());
        Client client = loadClient(clientId);
        assertCanEdit(client);

        BranchPaymentMethod branchPaymentMethod = branchPaymentMethodRepository.findById(request.branchPaymentMethodId())
                .filter(found -> found.getBranchId().equals(client.getBranchId()))
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] payDownAccount - payment method not found in branch, id={}, branchId={}",
                            request.branchPaymentMethodId(), client.getBranchId());
                    return new ResourceNotFoundException("BranchPaymentMethod not found in this branch: " + request.branchPaymentMethodId());
                });
        if (!Boolean.TRUE.equals(branchPaymentMethod.getActive())) {
            log.error("[ERROR] [FAIL] payDownAccount - payment method disabled, id={}", branchPaymentMethod.getId());
            throw new BusinessRuleViolationException("Cannot collect through a disabled payment method: " + branchPaymentMethod.getId());
        }
        if (branchPaymentMethod.getPaymentType() == PaymentType.CURRENT_ACCOUNT) {
            log.error("[ERROR] [FAIL] payDownAccount - cannot pay a running tab with CURRENT_ACCOUNT itself, clientId={}", clientId);
            throw new BusinessRuleViolationException("Cannot collect a running-tab payment through CURRENT_ACCOUNT");
        }
        if (request.amount().compareTo(client.getCurrentAccountAmount()) > 0) {
            log.error("[ERROR] [FAIL] payDownAccount - amount exceeds balance, clientId={}, amount={}, balance={}",
                    clientId, request.amount(), client.getCurrentAccountAmount());
            throw new BusinessRuleViolationException("Payment amount exceeds the client's current account balance");
        }

        AuthenticatedUser current = SecurityUtils.currentUser();
        ClientAccountPayment payment = ClientAccountPayment.builder()
                .branchId(client.getBranchId())
                .clientId(clientId)
                .amount(request.amount())
                .branchPaymentMethodId(branchPaymentMethod.getId())
                .referenceName(request.referenceName())
                .paidBy(current.accountId())
                .build();
        ClientAccountPayment saved = clientAccountPaymentRepository.save(payment);

        client.setCurrentAccountAmount(client.getCurrentAccountAmount().subtract(request.amount()));
        Client savedClient = clientRepository.save(client);

        String clientName = StringUtils.hasText(savedClient.getFullName()) ? savedClient.getFullName() : savedClient.getWhatsappNumber();
        log.info("[INFO] [END] payDownAccount - clientId={}, amount={}, remainingBalance={}",
                clientId, request.amount(), savedClient.getCurrentAccountAmount());
        return new ClientAccountPaymentResponse(
                saved.getId(), clientId, clientName, saved.getAmount(), branchPaymentMethod.getPaymentType(),
                saved.getReferenceName(), savedClient.getCurrentAccountAmount(), saved.getPaidBy(), saved.getPaidAt());
    }

    /**
     * Loads a Client by id.
     *
     * @param id the Client id to look up
     * @return the matching {@link Client}
     * @throws ResourceNotFoundException if no Client exists with that id
     */
    private Client loadClient(UUID id) {
        return clientRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] loadClient - client not found, id={}", id);
                    return new ResourceNotFoundException("Client not found: " + id);
                });
    }

    /**
     * Verifies the caller is allowed to view the given Client: SUPER_ADMIN
     * always, or the OWNER of that Client's own Branch. EMPLOYEE is
     * intentionally excluded, matching the debtors panel restriction in the
     * roles matrix.
     *
     * @param client the loaded entity to check access against
     * @throws AccessDeniedException if the caller does not satisfy any of the above
     */
    private void assertCanView(Client client) {
        AuthenticatedUser current = SecurityUtils.currentUser();
        boolean allowed = current.role() == Role.SUPER_ADMIN
                || (current.role() == Role.OWNER && client.getBranchId().equals(current.branchId()));
        if (!allowed) {
            log.warn("[WARN] [ACCESS_DENIED] client id={} not viewable by role={}, callerBranchId={}",
                    client.getId(), current.role(), current.branchId());
            throw new AccessDeniedException("Not authorized to view this client");
        }
    }

    /**
     * Verifies the caller is allowed to edit the given Client: SUPER_ADMIN
     * always, or any OWNER/EMPLOYEE of that Client's own Branch.
     *
     * @param client the loaded entity to check access against
     * @throws AccessDeniedException if the caller does not satisfy any of the above
     */
    private void assertCanEdit(Client client) {
        AuthenticatedUser current = SecurityUtils.currentUser();
        boolean allowed = current.role() == Role.SUPER_ADMIN || client.getBranchId().equals(current.branchId());
        if (!allowed) {
            log.warn("[WARN] [ACCESS_DENIED] client id={} not editable by role={}, callerBranchId={}",
                    client.getId(), current.role(), current.branchId());
            throw new AccessDeniedException("Not authorized to edit this client");
        }
    }
}
