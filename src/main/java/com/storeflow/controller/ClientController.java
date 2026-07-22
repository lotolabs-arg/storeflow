package com.storeflow.controller;

import com.storeflow.dto.ClientAccountPaymentRequest;
import com.storeflow.dto.ClientAccountPaymentResponse;
import com.storeflow.dto.ClientFindOrCreateRequest;
import com.storeflow.dto.ClientResponse;
import com.storeflow.dto.ClientUpdateRequest;
import com.storeflow.mapper.ClientMapper;
import com.storeflow.model.Client;
import com.storeflow.service.ClientService;
import com.storeflow.service.ClientService.FindOrCreateResult;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * REST endpoints for {@link Client} management: lazy creation/unification at
 * checkout, listing/search (debtors panel and POS picker alike), lookup,
 * profile/running-tab management, and recording running-tab payoffs.
 * <p>
 * Endpoints scoped by {@code branchId} in the URL enforce access directly via
 * {@code @PreAuthorize}. Endpoints scoped only by the Client's own
 * {@code id} (no branchId in the path) additionally rely on a service-layer
 * ownership check, since the Client's branch is only known once it is
 * loaded from the database.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class ClientController {

    private final ClientService clientService;
    private final ClientMapper clientMapper;

    /**
     * Finds the Client with the given WhatsApp number within a Branch, or
     * creates a new, lightweight one if none exists yet. Any of the three
     * roles may call this — it is the cashier's checkout action.
     *
     * @param branchId the Branch to search/create under
     * @param request  the WhatsApp number and name captured at checkout
     * @return {@code 200 OK} with the existing Client, or {@code 201 Created} with a newly created one
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or #branchId == authentication.principal.branchId()")
    @PostMapping("/api/branches/{branchId}/clients/find-or-create")
    public ResponseEntity<ClientResponse> findOrCreate(@PathVariable UUID branchId, @Valid @RequestBody ClientFindOrCreateRequest request) {
        log.info("[INFO] [START] POST /api/branches/{}/clients/find-or-create - whatsappNumber={}", branchId, request.whatsappNumber());
        FindOrCreateResult result = clientService.findOrCreate(branchId, request);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        log.info("[INFO] [END] POST /api/branches/{}/clients/find-or-create - id={}, created={}", branchId, result.client().getId(), result.created());
        return ResponseEntity.status(status).body(clientMapper.toResponse(result.client()));
    }

    /**
     * Lists every Client belonging to a Branch, optionally filtered by a
     * search term and/or running-tab eligibility. SUPER_ADMIN, or any
     * OWNER/EMPLOYEE of that same branch — an EMPLOYEE can already edit any
     * Client's profile via {@link #update}, so being able to find one by
     * name/whatsapp/DNI here (e.g. to attach it to a sale, or to collect a
     * running-tab payment in the POS) is not a further privilege escalation.
     * The debtors-panel usage of this same endpoint (browsing the full list
     * with no search term) is still only meaningfully actionable by an Owner
     * from the dedicated Clientes screen.
     *
     * @param branchId          the Branch id to filter by
     * @param search            optional whatsapp/name/DNI search term
     * @param hasCurrentAccount optional running-tab eligibility filter
     * @return {@code 200 OK} with the matching Clients
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or #branchId == authentication.principal.branchId()")
    @GetMapping("/api/branches/{branchId}/clients")
    public ResponseEntity<List<ClientResponse>> getByBranchId(@PathVariable UUID branchId,
                                                               @RequestParam(required = false) String search,
                                                               @RequestParam(required = false) Boolean hasCurrentAccount) {
        log.info("[INFO] [START] GET /api/branches/{}/clients - search={}, hasCurrentAccount={}", branchId, search, hasCurrentAccount);
        List<ClientResponse> clients = clientService.getByBranchId(branchId, search, hasCurrentAccount).stream()
                .map(clientMapper::toResponse)
                .toList();
        log.info("[INFO] [END] GET /api/branches/{}/clients - count={}", branchId, clients.size());
        return ResponseEntity.ok(clients);
    }

    /**
     * Fetches a single Client by id. SUPER_ADMIN, or the Owner of that
     * Client's branch — verified inside {@code ClientService}. EMPLOYEE
     * cannot fetch this directly, matching the debtors panel restriction.
     *
     * @param id the Client id
     * @return {@code 200 OK} with the matching Client
     */
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OWNER')")
    @GetMapping("/api/clients/{id}")
    public ResponseEntity<ClientResponse> getById(@PathVariable UUID id) {
        log.info("[INFO] [START] GET /api/clients/{}", id);
        Client client = clientService.getById(id);
        log.info("[INFO] [END] GET /api/clients/{}", id);
        return ResponseEntity.ok(clientMapper.toResponse(client));
    }

    /**
     * Completes a Client's profile and manages its running-tab eligibility.
     * SUPER_ADMIN, or any OWNER/EMPLOYEE of that Client's own branch —
     * verified inside {@code ClientService}.
     *
     * @param id      the Client id to update
     * @param request the new field values
     * @return {@code 200 OK} with the updated Client
     */
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OWNER', 'EMPLOYEE')")
    @PatchMapping("/api/clients/{id}")
    public ResponseEntity<ClientResponse> update(@PathVariable UUID id, @Valid @RequestBody ClientUpdateRequest request) {
        log.info("[INFO] [START] PATCH /api/clients/{}", id);
        Client client = clientService.update(id, request);
        log.info("[INFO] [END] PATCH /api/clients/{}", id);
        return ResponseEntity.ok(clientMapper.toResponse(client));
    }

    /**
     * Records a Client's payment against their running-tab balance. SUPER_ADMIN,
     * or any OWNER/EMPLOYEE of that Client's own branch — verified inside
     * {@code ClientService}. This is the counter action for a client walking
     * in to pay down (partially or fully) what they owe; it is not a Sale.
     *
     * @param id      the Client paying down their tab
     * @param request the amount paid and how it was collected
     * @return {@code 200 OK} with the recorded payment and the resulting balance
     */
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OWNER', 'EMPLOYEE')")
    @PostMapping("/api/clients/{id}/account-payments")
    public ResponseEntity<ClientAccountPaymentResponse> payDownAccount(@PathVariable UUID id, @Valid @RequestBody ClientAccountPaymentRequest request) {
        log.info("[INFO] [START] POST /api/clients/{}/account-payments - amount={}", id, request.amount());
        ClientAccountPaymentResponse response = clientService.payDownAccount(id, request);
        log.info("[INFO] [END] POST /api/clients/{}/account-payments - remainingAccountAmount={}", id, response.remainingAccountAmount());
        return ResponseEntity.ok(response);
    }
}
