package com.storeflow.service;

import com.storeflow.dto.SaleCreateRequest;
import com.storeflow.dto.SaleItemRequest;
import com.storeflow.dto.SalePaymentMethodRequest;
import com.storeflow.exception.BusinessRuleViolationException;
import com.storeflow.exception.ResourceNotFoundException;
import com.storeflow.model.Branch;
import com.storeflow.model.BranchPaymentMethod;
import com.storeflow.model.BranchStatus;
import com.storeflow.model.Client;
import com.storeflow.model.PaymentType;
import com.storeflow.model.Product;
import com.storeflow.model.Sale;
import com.storeflow.model.SaleItem;
import com.storeflow.model.SalePaymentMethod;
import com.storeflow.model.SaleStatus;
import com.storeflow.model.SellerType;
import com.storeflow.repository.BranchPaymentMethodRepository;
import com.storeflow.repository.BranchRepository;
import com.storeflow.repository.ClientRepository;
import com.storeflow.repository.ProductRepository;
import com.storeflow.repository.SaleItemRepository;
import com.storeflow.repository.SalePaymentMethodRepository;
import com.storeflow.repository.SaleRepository;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Business logic for {@link Sale}: checkout creation with its full pricing
 * pipeline, lookup, and cancellation.
 * <p>
 * Pricing pipeline applied by {@link #create(UUID, SaleCreateRequest)}:
 * each {@link SaleItem}'s price is snapshotted from the current
 * {@link Product#getSalePrice()} and summed into the product subtotal; the
 * sale's own manual {@code adjustmentAmount}, if any, is added to that
 * subtotal as if it were one more line item, giving the total-to-cover. The
 * seller splits that total-to-cover across one or more
 * {@link SalePaymentMethod} portions, each recording only where the money
 * physically came from ({@code baseAmount}) — payment portions never carry
 * any surcharge/discount math. Separately, the sale's single recargo/descuento
 * ({@code feeAmount}, see {@link #computeFee}) is a pure percentage of the
 * plain product subtotal, picked from whichever payment method(s) were used —
 * it never depends on how much was assigned to any one portion. The sale's
 * final {@code amount} is {@code totalToCover ± feeAmount}, computed directly
 * from those three components every time, never by summing payment portions.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SaleService {

    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;
    private final SalePaymentMethodRepository salePaymentMethodRepository;
    private final BranchRepository branchRepository;
    private final ProductRepository productRepository;
    private final BranchPaymentMethodRepository branchPaymentMethodRepository;
    private final ClientRepository clientRepository;

    /**
     * A Sale together with its line items (each paired with the Product it
     * refers to) and payment portions (each paired with the
     * BranchPaymentMethod it was paid through), always fetched and returned
     * together so API responses can be composed without extra lookups.
     *
     * @param sale     the Sale entity
     * @param items    the sale's line items, paired with their Product
     * @param payments the sale's payment portions, paired with their BranchPaymentMethod
     */
    public record SaleDetails(Sale sale, List<SaleItemDetail> items, List<SalePaymentMethodDetail> payments) {
    }

    /**
     * A persisted {@link SaleItem} paired with the {@link Product} it sold.
     *
     * @param saleItem the line item entity
     * @param product  the Product sold
     */
    public record SaleItemDetail(SaleItem saleItem, Product product) {
    }

    /**
     * A persisted {@link SalePaymentMethod} paired with the
     * {@link BranchPaymentMethod} it was paid through.
     *
     * @param salePaymentMethod  the payment portion entity
     * @param branchPaymentMethod the configuration paid through
     */
    public record SalePaymentMethodDetail(SalePaymentMethod salePaymentMethod, BranchPaymentMethod branchPaymentMethod) {
    }

    /**
     * A validated incoming payment request paired with the
     * {@link BranchPaymentMethod} it resolved to, used only while pricing a
     * sale's payment split in {@link #create(UUID, SaleCreateRequest)}.
     *
     * @param request             the incoming payment portion
     * @param branchPaymentMethod the configuration it was validated against
     */
    private record ResolvedPayment(SalePaymentMethodRequest request, BranchPaymentMethod branchPaymentMethod) {
    }

    /**
     * A sale's single recargo/descuento, computed by {@link #computeFee}. A
     * {@code null} reference (not this record) represents "no fee applies".
     *
     * @param paymentType  the {@link PaymentType} whose configuration produced this fee
     * @param percentage   the percentage applied
     * @param isSurcharge  {@code true} = recargo (added), {@code false} = descuento (subtracted)
     * @param amount       the resulting peso amount, never negative — {@code productSubtotal * percentage / 100}
     */
    private record SaleFee(PaymentType paymentType, BigDecimal percentage, Boolean isSurcharge, BigDecimal amount) {
    }

    /**
     * Creates a new Sale: validates and prices every line item against
     * current Product data (decrementing stock as it goes), applies the
     * sale's own manual adjustment (if any) to the product subtotal, validates
     * and prices every payment portion against its BranchPaymentMethod
     * (snapshotting its percentage), and applies the running-tab effect on
     * the Client when {@code CURRENT_ACCOUNT} is used.
     *
     * @param branchId the Branch this sale is made at
     * @param request  the items, adjustment and payments for this sale
     * @return the persisted {@link SaleDetails}
     * @throws ResourceNotFoundException      if the Branch, a Product, a BranchPaymentMethod or the Client does not exist (in this Branch)
     * @throws BusinessRuleViolationException if the Branch is not {@code ACTIVE}, a Product/BranchPaymentMethod is disabled,
     *                                        a non-fractionable Product is sold in a fractional quantity, stock would go negative
     *                                        and {@code Branch.allowNegativeStock} is {@code false}, the adjustment fields
     *                                        are only partially present, the adjustment leaves a negative total to cover,
     *                                        payment {@code baseAmount}s do not sum to that total, or a running-tab rule
     *                                        is violated
     * @throws AccessDeniedException          if the caller is SUPER_ADMIN, who cannot operate the POS
     */
    @Transactional
    public SaleDetails create(UUID branchId, SaleCreateRequest request) {
        log.info("[INFO] [START] create - branchId={}, itemCount={}, paymentCount={}",
                branchId, request.items().size(), request.payments().size());

        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] create - branch not found, branchId={}", branchId);
                    return new ResourceNotFoundException("Branch not found: " + branchId);
                });
        if (branch.getStatus() != BranchStatus.ACTIVE) {
            log.error("[ERROR] [FAIL] create - branch not ACTIVE, branchId={}, status={}", branchId, branch.getStatus());
            throw new BusinessRuleViolationException("Cannot register a sale under a branch with status " + branch.getStatus());
        }

        AuthenticatedUser current = SecurityUtils.currentUser();
        SellerType sellerType = resolveSellerType(current);
        validateAdjustment(request);

        List<SaleItemDetail> itemDetails = new ArrayList<>();
        BigDecimal productSubtotal = BigDecimal.ZERO;
        for (SaleItemRequest itemRequest : request.items()) {
            Product product = productRepository.findById(itemRequest.productId())
                    .filter(found -> found.getBranchId().equals(branchId))
                    .orElseThrow(() -> {
                        log.error("[ERROR] [FAIL] create - product not found in branch, productId={}, branchId={}", itemRequest.productId(), branchId);
                        return new ResourceNotFoundException("Product not found in this branch: " + itemRequest.productId());
                    });
            if (!Boolean.TRUE.equals(product.getActive())) {
                log.error("[ERROR] [FAIL] create - product disabled, productId={}", product.getId());
                throw new BusinessRuleViolationException("Cannot sell a disabled product: " + product.getId());
            }
            if (!Boolean.TRUE.equals(product.getFractionable()) && itemRequest.quantity().stripTrailingZeros().scale() > 0) {
                log.error("[ERROR] [FAIL] create - fractional quantity for non-fractionable product, productId={}, quantity={}",
                        product.getId(), itemRequest.quantity());
                throw new BusinessRuleViolationException("Product is not fractionable, quantity must be a whole number: " + product.getId());
            }
            BigDecimal newStock = product.getInStock().subtract(itemRequest.quantity());
            if (newStock.compareTo(BigDecimal.ZERO) < 0 && !Boolean.TRUE.equals(branch.getAllowNegativeStock())) {
                log.error("[ERROR] [FAIL] create - insufficient stock, productId={}, inStock={}, requested={}",
                        product.getId(), product.getInStock(), itemRequest.quantity());
                throw new BusinessRuleViolationException("Insufficient stock for product: " + product.getId());
            }
            product.setInStock(newStock);
            Product savedProduct = productRepository.save(product);

            BigDecimal subtotal = savedProduct.getSalePrice().multiply(itemRequest.quantity()).setScale(2, RoundingMode.HALF_UP);
            SaleItem saleItem = SaleItem.builder()
                    .productId(savedProduct.getId())
                    .quantity(itemRequest.quantity())
                    .unitPriceAtSale(savedProduct.getSalePrice())
                    .subtotal(subtotal)
                    .build();
            itemDetails.add(new SaleItemDetail(saleItem, savedProduct));
            productSubtotal = productSubtotal.add(subtotal);
        }

        BigDecimal totalToCover = request.adjustmentAmount() != null
                ? productSubtotal.add(request.adjustmentAmount()).setScale(2, RoundingMode.HALF_UP)
                : productSubtotal;
        if (totalToCover.compareTo(BigDecimal.ZERO) < 0) {
            log.error("[ERROR] [FAIL] create - adjustment leaves a negative total to cover, productSubtotal={}, adjustmentAmount={}",
                    productSubtotal, request.adjustmentAmount());
            throw new BusinessRuleViolationException("Sale adjustment leaves a negative total to cover");
        }

        BigDecimal baseAmountSum = request.payments().stream()
                .map(SalePaymentMethodRequest::baseAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (baseAmountSum.compareTo(totalToCover) != 0) {
            log.error("[ERROR] [FAIL] create - payment baseAmounts do not sum to the total to cover, sum={}, totalToCover={}",
                    baseAmountSum, totalToCover);
            throw new BusinessRuleViolationException("Payment baseAmounts must sum to the product subtotal plus any sale adjustment");
        }

        List<ResolvedPayment> resolvedPayments = new ArrayList<>();
        for (SalePaymentMethodRequest paymentRequest : request.payments()) {
            BranchPaymentMethod branchPaymentMethod = branchPaymentMethodRepository.findById(paymentRequest.branchPaymentMethodId())
                    .filter(found -> found.getBranchId().equals(branchId))
                    .orElseThrow(() -> {
                        log.error("[ERROR] [FAIL] create - payment method not found in branch, id={}, branchId={}",
                                paymentRequest.branchPaymentMethodId(), branchId);
                        return new ResourceNotFoundException("BranchPaymentMethod not found in this branch: " + paymentRequest.branchPaymentMethodId());
                    });
            if (!Boolean.TRUE.equals(branchPaymentMethod.getActive())) {
                log.error("[ERROR] [FAIL] create - payment method disabled, id={}", branchPaymentMethod.getId());
                throw new BusinessRuleViolationException("Cannot pay through a disabled payment method: " + branchPaymentMethod.getId());
            }
            resolvedPayments.add(new ResolvedPayment(paymentRequest, branchPaymentMethod));
        }

        SaleFee fee = computeFee(resolvedPayments, productSubtotal);

        List<SalePaymentMethodDetail> paymentDetails = new ArrayList<>();
        BigDecimal currentAccountPortion = BigDecimal.ZERO;
        for (ResolvedPayment resolved : resolvedPayments) {
            SalePaymentMethod salePaymentMethod = SalePaymentMethod.builder()
                    .branchPaymentMethodId(resolved.branchPaymentMethod().getId())
                    .baseAmount(resolved.request().baseAmount())
                    .referenceName(resolved.request().referenceName())
                    .build();
            paymentDetails.add(new SalePaymentMethodDetail(salePaymentMethod, resolved.branchPaymentMethod()));

            if (resolved.branchPaymentMethod().getPaymentType() == PaymentType.CURRENT_ACCOUNT) {
                currentAccountPortion = currentAccountPortion.add(resolved.request().baseAmount());
            }
        }

        BigDecimal saleAmount = totalToCover;
        if (fee != null) {
            saleAmount = Boolean.TRUE.equals(fee.isSurcharge())
                    ? totalToCover.add(fee.amount())
                    : totalToCover.subtract(fee.amount());
        }

        Client client = null;
        if (request.clientId() != null) {
            client = clientRepository.findById(request.clientId())
                    .filter(found -> found.getBranchId().equals(branchId))
                    .orElseThrow(() -> {
                        log.error("[ERROR] [FAIL] create - client not found in branch, clientId={}, branchId={}", request.clientId(), branchId);
                        return new ResourceNotFoundException("Client not found in this branch: " + request.clientId());
                    });
        }

        if (currentAccountPortion.compareTo(BigDecimal.ZERO) > 0) {
            if (client == null) {
                log.error("[ERROR] [FAIL] create - CURRENT_ACCOUNT payment without a client, branchId={}", branchId);
                throw new BusinessRuleViolationException("A client is required to pay via CURRENT_ACCOUNT");
            }
            if (!Boolean.TRUE.equals(client.getHasCurrentAccount())) {
                log.error("[ERROR] [FAIL] create - client not eligible for running tab, clientId={}", client.getId());
                throw new BusinessRuleViolationException("Client is not eligible for a running tab: " + client.getId());
            }
            BigDecimal newAccountAmount = client.getCurrentAccountAmount().add(currentAccountPortion);
            if (client.getCurrentAccountLimit() != null && newAccountAmount.compareTo(client.getCurrentAccountLimit()) > 0) {
                log.error("[ERROR] [FAIL] create - running tab limit exceeded, clientId={}, newAmount={}, limit={}",
                        client.getId(), newAccountAmount, client.getCurrentAccountLimit());
                throw new BusinessRuleViolationException("This sale would exceed the client's running tab limit: " + client.getId());
            }
            client.setCurrentAccountAmount(newAccountAmount);
            clientRepository.save(client);
        }

        Sale sale = Sale.builder()
                .branchId(branchId)
                .sellerType(sellerType)
                .sellerId(current.accountId())
                .clientId(request.clientId())
                .amount(saleAmount)
                .adjustmentAmount(request.adjustmentAmount())
                .adjustmentDescription(request.adjustmentDescription())
                .feePaymentType(fee != null ? fee.paymentType() : null)
                .feePercentage(fee != null ? fee.percentage() : null)
                .feeIsSurcharge(fee != null ? fee.isSurcharge() : null)
                .feeAmount(fee != null ? fee.amount() : null)
                .fiscallyInvoiced(Boolean.TRUE.equals(request.fiscallyInvoiced()))
                .build();
        Sale savedSale = saleRepository.save(sale);

        List<SaleItemDetail> savedItemDetails = new ArrayList<>();
        for (SaleItemDetail detail : itemDetails) {
            detail.saleItem().setSaleId(savedSale.getId());
            SaleItem savedItem = saleItemRepository.save(detail.saleItem());
            savedItemDetails.add(new SaleItemDetail(savedItem, detail.product()));
        }

        List<SalePaymentMethodDetail> savedPaymentDetails = new ArrayList<>();
        for (SalePaymentMethodDetail detail : paymentDetails) {
            detail.salePaymentMethod().setSaleId(savedSale.getId());
            SalePaymentMethod savedPayment = salePaymentMethodRepository.save(detail.salePaymentMethod());
            savedPaymentDetails.add(new SalePaymentMethodDetail(savedPayment, detail.branchPaymentMethod()));
        }

        log.info("[INFO] [END] create - id={}, branchId={}, amount={}", savedSale.getId(), branchId, savedSale.getAmount());
        return new SaleDetails(savedSale, savedItemDetails, savedPaymentDetails);
    }

    /**
     * Fetches a Sale by id, together with its items and payments, after
     * verifying the caller is allowed to see it — SUPER_ADMIN, an OWNER of
     * that Sale's own Branch, or an EMPLOYEE who made that specific sale.
     *
     * @param id the Sale id to look up
     * @return the matching {@link SaleDetails}
     * @throws ResourceNotFoundException if no Sale exists with that id
     * @throws AccessDeniedException     if the caller is not allowed to view it
     */
    @Transactional(readOnly = true)
    public SaleDetails getById(UUID id) {
        log.info("[INFO] [START] getById - id={}", id);
        Sale sale = loadSale(id);
        assertCanView(sale);
        SaleDetails details = loadDetails(sale);
        log.info("[INFO] [END] getById - id={}", id);
        return details;
    }

    /**
     * Fetches every Sale belonging to a Branch, together with each one's
     * items and payments, optionally filtered by status. An EMPLOYEE caller
     * only ever sees Sales they made themselves; SUPER_ADMIN and OWNER see
     * every Sale in the Branch.
     *
     * @param branchId the Branch id to search by
     * @param status   when non-null, filters to Sales matching that status
     * @return the matching Sales, possibly empty
     */
    @Transactional(readOnly = true)
    public List<SaleDetails> getByBranchId(UUID branchId, SaleStatus status) {
        log.info("[INFO] [START] getByBranchId - branchId={}, status={}", branchId, status);
        AuthenticatedUser current = SecurityUtils.currentUser();
        List<Sale> sales = saleRepository.findByBranchId(branchId).stream()
                .filter(sale -> status == null || status == sale.getStatus())
                .filter(sale -> current.role() != Role.EMPLOYEE || sale.getSellerId().equals(current.accountId()))
                .toList();
        List<SaleDetails> results = sales.stream().map(this::loadDetails).toList();
        log.info("[INFO] [END] getByBranchId - branchId={}, count={}", branchId, results.size());
        return results;
    }

    /**
     * Cancels a Sale: reverses its stock effect on every sold Product, and —
     * if any payment portion used {@code CURRENT_ACCOUNT} — reverses that
     * amount from the Client's running-tab balance. Any OWNER/EMPLOYEE of the
     * Sale's own Branch may cancel any Sale in it, not only their own.
     *
     * @param id the Sale id to cancel
     * @return the updated {@link SaleDetails}
     * @throws ResourceNotFoundException      if no Sale exists with that id
     * @throws AccessDeniedException          if the caller is not allowed to cancel it
     * @throws BusinessRuleViolationException if the Sale is already {@code CANCELLED}
     */
    @Transactional
    public SaleDetails cancel(UUID id) {
        log.info("[INFO] [START] cancel - id={}", id);
        Sale sale = loadSale(id);
        assertCanCancel(sale);
        if (sale.getStatus() == SaleStatus.CANCELLED) {
            log.error("[ERROR] [FAIL] cancel - already cancelled, id={}", id);
            throw new BusinessRuleViolationException("Sale is already cancelled: " + id);
        }

        List<SaleItem> items = saleItemRepository.findBySaleId(id);
        for (SaleItem item : items) {
            Product product = loadProduct(item.getProductId());
            product.setInStock(product.getInStock().add(item.getQuantity()));
            productRepository.save(product);
        }

        if (sale.getClientId() != null) {
            List<SalePaymentMethod> payments = salePaymentMethodRepository.findBySaleId(id);
            for (SalePaymentMethod payment : payments) {
                BranchPaymentMethod branchPaymentMethod = loadBranchPaymentMethod(payment.getBranchPaymentMethodId());
                if (branchPaymentMethod.getPaymentType() == PaymentType.CURRENT_ACCOUNT) {
                    Client client = clientRepository.findById(sale.getClientId())
                            .orElseThrow(() -> {
                                log.error("[ERROR] [FAIL] cancel - client not found, clientId={}", sale.getClientId());
                                return new ResourceNotFoundException("Client not found: " + sale.getClientId());
                            });
                    client.setCurrentAccountAmount(client.getCurrentAccountAmount().subtract(payment.getBaseAmount()));
                    clientRepository.save(client);
                }
            }
        }

        AuthenticatedUser current = SecurityUtils.currentUser();
        sale.setStatus(SaleStatus.CANCELLED);
        sale.setCancelledBy(current.accountId());
        Sale savedSale = saleRepository.save(sale);

        log.info("[INFO] [END] cancel - id={}", id);
        return loadDetails(savedSale);
    }

    /**
     * Resolves the {@link SellerType} for the currently authenticated
     * principal. SUPER_ADMIN cannot operate the POS.
     *
     * @param current the authenticated principal
     * @return {@link SellerType#OWNER} or {@link SellerType#EMPLOYEE}
     * @throws AccessDeniedException if the caller is SUPER_ADMIN
     */
    private SellerType resolveSellerType(AuthenticatedUser current) {
        return switch (current.role()) {
            case OWNER -> SellerType.OWNER;
            case EMPLOYEE -> SellerType.EMPLOYEE;
            case SUPER_ADMIN -> {
                log.error("[ERROR] [FAIL] resolveSellerType - SUPER_ADMIN cannot operate the POS");
                throw new AccessDeniedException("SUPER_ADMIN cannot register a sale");
            }
        };
    }

    /**
     * Verifies the sale's own adjustment fields are either both present or
     * both absent — a fixed amount without a justification (or vice versa)
     * is never valid.
     *
     * @param request the incoming sale creation request
     * @throws BusinessRuleViolationException if the fields are only partially present
     */
    private void validateAdjustment(SaleCreateRequest request) {
        boolean hasAmount = request.adjustmentAmount() != null;
        boolean hasDescription = StringUtils.hasText(request.adjustmentDescription());
        if (hasAmount != hasDescription) {
            log.error("[ERROR] [FAIL] validateAdjustment - adjustmentAmount/adjustmentDescription must both be present or both absent");
            throw new BusinessRuleViolationException(
                    "adjustmentAmount and adjustmentDescription must both be present together, or both be absent");
        }
    }

    /**
     * Picks the sale's single recargo/descuento, a pure percentage of the
     * plain {@code productSubtotal} that is completely independent of how
     * much was assigned to any individual payment portion:
     * <ul>
     *     <li>Exactly one payment method: applies that method's own percentage
     *     directly — recargo if {@code isSurcharge}, descuento otherwise. No fee
     *     if its percentage is {@code 0}.</li>
     *     <li>Two or more payment methods: only a recargo can ever apply — a
     *     descuento-type method never grants its discount when combined with
     *     another payment method. Picks the single highest percentage among the
     *     surcharge-type methods actually used (first one found, if there is a
     *     tie); no fee at all if none of the methods used is a surcharge type.</li>
     * </ul>
     * In every case the percentage is applied over {@code productSubtotal} alone
     * (never the sale's {@code adjustmentAmount}, never any payment portion's
     * {@code baseAmount}) — the amount entered for any given payment method has
     * no bearing whatsoever on this calculation.
     *
     * @param resolved        every payment portion of the sale, already validated against its BranchPaymentMethod
     * @param productSubtotal the sale's plain product subtotal (before the sale-level adjustment)
     * @return the fee to apply, or {@code null} if none applies
     */
    private SaleFee computeFee(List<ResolvedPayment> resolved, BigDecimal productSubtotal) {
        if (resolved.size() == 1) {
            BranchPaymentMethod only = resolved.get(0).branchPaymentMethod();
            if (only.getPercentage().compareTo(BigDecimal.ZERO) <= 0) {
                return null;
            }
            return new SaleFee(only.getPaymentType(), only.getPercentage(), only.getIsSurcharge(),
                    feeAmountOf(productSubtotal, only.getPercentage()));
        }

        BranchPaymentMethod winner = resolved.stream()
                .map(ResolvedPayment::branchPaymentMethod)
                .filter(bpm -> Boolean.TRUE.equals(bpm.getIsSurcharge()))
                .max(Comparator.comparing(BranchPaymentMethod::getPercentage))
                .orElse(null);
        if (winner == null || winner.getPercentage().compareTo(BigDecimal.ZERO) <= 0) {
            return null;
        }
        return new SaleFee(winner.getPaymentType(), winner.getPercentage(), true,
                feeAmountOf(productSubtotal, winner.getPercentage()));
    }

    /**
     * {@code productSubtotal * percentage / 100}, rounded to 2 decimal places.
     *
     * @param productSubtotal the base the percentage is applied over
     * @param percentage      the percentage to apply
     * @return the resulting peso amount, never negative
     */
    private BigDecimal feeAmountOf(BigDecimal productSubtotal, BigDecimal percentage) {
        BigDecimal fraction = percentage.divide(BigDecimal.valueOf(100), 10, RoundingMode.HALF_UP);
        return productSubtotal.multiply(fraction).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Loads a Sale by id.
     *
     * @param id the Sale id to look up
     * @return the matching {@link Sale}
     * @throws ResourceNotFoundException if no Sale exists with that id
     */
    private Sale loadSale(UUID id) {
        return saleRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] loadSale - sale not found, id={}", id);
                    return new ResourceNotFoundException("Sale not found: " + id);
                });
    }

    /**
     * Loads every item and payment portion for a Sale, paired with their
     * related Product/BranchPaymentMethod, composing the full {@link SaleDetails}.
     *
     * @param sale the Sale to load details for
     * @return the composed {@link SaleDetails}
     */
    private SaleDetails loadDetails(Sale sale) {
        List<SaleItemDetail> items = saleItemRepository.findBySaleId(sale.getId()).stream()
                .map(item -> new SaleItemDetail(item, loadProduct(item.getProductId())))
                .toList();
        List<SalePaymentMethodDetail> payments = salePaymentMethodRepository.findBySaleId(sale.getId()).stream()
                .map(payment -> new SalePaymentMethodDetail(payment, loadBranchPaymentMethod(payment.getBranchPaymentMethodId())))
                .toList();
        return new SaleDetails(sale, items, payments);
    }

    /**
     * Loads a Product by id.
     *
     * @param productId the Product id to look up
     * @return the matching {@link Product}
     * @throws ResourceNotFoundException if no Product exists with that id
     */
    private Product loadProduct(UUID productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] loadProduct - product not found, id={}", productId);
                    return new ResourceNotFoundException("Product not found: " + productId);
                });
    }

    /**
     * Loads a BranchPaymentMethod by id.
     *
     * @param branchPaymentMethodId the BranchPaymentMethod id to look up
     * @return the matching {@link BranchPaymentMethod}
     * @throws ResourceNotFoundException if no BranchPaymentMethod exists with that id
     */
    private BranchPaymentMethod loadBranchPaymentMethod(UUID branchPaymentMethodId) {
        return branchPaymentMethodRepository.findById(branchPaymentMethodId)
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] loadBranchPaymentMethod - not found, id={}", branchPaymentMethodId);
                    return new ResourceNotFoundException("BranchPaymentMethod not found: " + branchPaymentMethodId);
                });
    }

    /**
     * Verifies the caller is allowed to view the given Sale: SUPER_ADMIN
     * always, an OWNER only for Sales in their own Branch, and an EMPLOYEE
     * only for Sales they made themselves.
     *
     * @param sale the loaded entity to check access against
     * @throws AccessDeniedException if the caller does not satisfy any of the above
     */
    private void assertCanView(Sale sale) {
        AuthenticatedUser current = SecurityUtils.currentUser();
        boolean allowed = current.role() == Role.SUPER_ADMIN
                || (current.role() == Role.OWNER && sale.getBranchId().equals(current.branchId()))
                || (current.role() == Role.EMPLOYEE && sale.getBranchId().equals(current.branchId()) && sale.getSellerId().equals(current.accountId()));
        if (!allowed) {
            log.warn("[WARN] [ACCESS_DENIED] sale id={} not viewable by role={}, callerAccountId={}", sale.getId(), current.role(), current.accountId());
            throw new AccessDeniedException("Not authorized to view this sale");
        }
    }

    /**
     * Verifies the caller is allowed to cancel the given Sale: SUPER_ADMIN
     * always, or any OWNER/EMPLOYEE of that Sale's own Branch — unlike
     * {@link #assertCanView}, an EMPLOYEE may cancel any Sale in their
     * Branch, not only their own.
     *
     * @param sale the loaded entity to check access against
     * @throws AccessDeniedException if the caller does not satisfy any of the above
     */
    private void assertCanCancel(Sale sale) {
        AuthenticatedUser current = SecurityUtils.currentUser();
        boolean allowed = current.role() == Role.SUPER_ADMIN || sale.getBranchId().equals(current.branchId());
        if (!allowed) {
            log.warn("[WARN] [ACCESS_DENIED] sale id={} not cancellable by role={}, callerBranchId={}", sale.getId(), current.role(), current.branchId());
            throw new AccessDeniedException("Not authorized to cancel this sale");
        }
    }
}
