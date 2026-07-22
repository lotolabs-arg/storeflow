package com.storeflow.service;

import com.storeflow.dto.CashClosingRequest;
import com.storeflow.dto.CashClosingResponse;
import com.storeflow.dto.CashRegisterReportResponse;
import com.storeflow.dto.CategorySalesReportItem;
import com.storeflow.dto.InvoicedTotalsReportItem;
import com.storeflow.dto.PaymentTypeTotalResponse;
import com.storeflow.dto.SaleAdjustmentDetailResponse;
import com.storeflow.dto.TopClientReportItem;
import com.storeflow.dto.TopProductReportItem;
import com.storeflow.dto.TopSellerReportItem;
import com.storeflow.dto.TransferDetailResponse;
import com.storeflow.exception.BusinessRuleViolationException;
import com.storeflow.exception.ResourceNotFoundException;
import com.storeflow.mapper.CashClosingMapper;
import com.storeflow.model.BranchPaymentMethod;
import com.storeflow.model.CashClosing;
import com.storeflow.model.Category;
import com.storeflow.model.Client;
import com.storeflow.model.Employee;
import com.storeflow.model.Owner;
import com.storeflow.model.PaymentType;
import com.storeflow.model.Product;
import com.storeflow.model.Sale;
import com.storeflow.model.SaleItem;
import com.storeflow.model.SalePaymentMethod;
import com.storeflow.model.SaleStatus;
import com.storeflow.model.SellerType;
import com.storeflow.repository.BranchPaymentMethodRepository;
import com.storeflow.repository.CashClosingRepository;
import com.storeflow.repository.CategoryRepository;
import com.storeflow.repository.ClientRepository;
import com.storeflow.repository.EmployeeRepository;
import com.storeflow.repository.OwnerRepository;
import com.storeflow.repository.ProductRepository;
import com.storeflow.repository.SaleItemRepository;
import com.storeflow.repository.SalePaymentMethodRepository;
import com.storeflow.repository.SaleRepository;
import com.storeflow.security.AuthenticatedUser;
import com.storeflow.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Read-only reporting over {@link Sale} data: the daily cash-register report
 * ("arqueo") together with its optional physical cash closing, sales
 * aggregated by Category, and rankings of top Products/Clients/Sellers.
 * <p>
 * Unlike other services in the system, most methods here return an already
 * fully-composed response DTO rather than an entity or entity-pairing record
 * — a report is not the read-only projection of a single persisted row, it
 * is itself the computed unit of work. {@link #closeCashRegister} is the
 * exception, since it does persist a real {@link CashClosing} row.
 * <p>
 * All date filtering treats {@link Sale#getSaleDate()} in the JVM's default
 * time zone, since StoreFlow does not (yet) track a per-Branch time zone.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportService {

    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;
    private final SalePaymentMethodRepository salePaymentMethodRepository;
    private final BranchPaymentMethodRepository branchPaymentMethodRepository;
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final ClientRepository clientRepository;
    private final OwnerRepository ownerRepository;
    private final EmployeeRepository employeeRepository;
    private final CashClosingRepository cashClosingRepository;
    private final CashClosingMapper cashClosingMapper;

    /**
     * A seller identity ({@code sellerId} + {@code sellerType}), used
     * internally as a grouping key for {@link #getTopSellers}.
     *
     * @param sellerId   resolves to {@code Owner.id} or {@code Employee.id} depending on {@code sellerType}
     * @param sellerType whether the seller is the Branch's Owner or an Employee
     */
    private record SellerKey(UUID sellerId, SellerType sellerType) {
    }

    /**
     * A {@link PaymentType}'s totals for {@link #computeTotalsByPaymentType},
     * split by whether the Sale each portion belongs to was invoiced or not.
     *
     * @param total       every portion, regardless of invoicing status
     * @param invoiced    only portions whose Sale was {@code fiscallyInvoiced}
     * @param notInvoiced only portions whose Sale was not {@code fiscallyInvoiced}
     */
    private record PaymentTypeAmounts(BigDecimal total, BigDecimal invoiced, BigDecimal notInvoiced) {
    }

    /**
     * Builds the daily cash-register report ("arqueo") for a Branch: totals
     * (split by invoiced/not invoiced) collected through each payment method
     * between 00:00 and 23:59 local time on {@code date}, an itemized
     * transfer list, every sale-level adjustment made that day, and the
     * recorded physical cash closing for that day, if any. Always computed
     * live from {@code COMPLETED} Sales — never blocks or depends on a
     * closing existing.
     *
     * @param branchId the Branch id to report on
     * @param date     the calendar day to report on; {@code null} defaults to today
     * @return the composed {@link CashRegisterReportResponse}
     */
    @Transactional(readOnly = true)
    public CashRegisterReportResponse getCashRegisterReport(UUID branchId, LocalDate date) {
        LocalDate targetDate = date != null ? date : LocalDate.now(ZoneId.systemDefault());
        log.info("[INFO] [START] getCashRegisterReport - branchId={}, date={}", branchId, targetDate);

        List<Sale> sales = loadCompletedSalesForDate(branchId, targetDate);
        Map<PaymentType, PaymentTypeAmounts> totalsByType = computeTotalsByPaymentType(sales);
        List<PaymentTypeTotalResponse> totals = new ArrayList<>();
        for (PaymentType paymentType : PaymentType.values()) {
            PaymentTypeAmounts amounts = totalsByType.get(paymentType);
            totals.add(new PaymentTypeTotalResponse(paymentType, amounts.total(), amounts.invoiced(), amounts.notInvoiced()));
        }
        List<TransferDetailResponse> transfers = computeTransfers(sales);
        List<SaleAdjustmentDetailResponse> adjustments = computeAdjustments(sales);

        CashClosingResponse closing = cashClosingRepository.findLatestByBranchIdAndClosingDate(branchId, targetDate)
                .map(cashClosingMapper::toResponse)
                .orElse(null);

        log.info("[INFO] [END] getCashRegisterReport - branchId={}, date={}, saleCount={}", branchId, targetDate, sales.size());
        return new CashRegisterReportResponse(targetDate, totals, transfers, adjustments, closing);
    }

    /**
     * Records the physical cash count for a day at a Branch, computing the
     * expected {@code CASH} total from that day's {@code COMPLETED} Sales at
     * this moment and the resulting difference. Recording this never blocks
     * or gates any sale, and can be done for any day, not only today.
     * <p>
     * Every call inserts a new, independent row — re-closing the same day
     * (e.g. to re-check the count later) never overwrites a prior closing;
     * both are kept as separate entries in that day's history. Each closing
     * always covers the whole day's expected total, recomputed fresh at the
     * moment it is recorded, together with whatever cash is physically in
     * the register at that moment.
     *
     * @param branchId the Branch this closing belongs to
     * @param request  the counted cash amount, optional notes, and optional day (defaults to today)
     * @return the persisted {@link CashClosing}
     */
    @Transactional
    public CashClosing closeCashRegister(UUID branchId, CashClosingRequest request) {
        LocalDate targetDate = request.closingDate() != null ? request.closingDate() : LocalDate.now(ZoneId.systemDefault());
        log.info("[INFO] [START] closeCashRegister - branchId={}, date={}, countedCashAmount={}",
                branchId, targetDate, request.countedCashAmount());

        List<Sale> sales = loadCompletedSalesForDate(branchId, targetDate);
        BigDecimal expectedCashAmount = computeTotalsByPaymentType(sales).get(PaymentType.CASH).total();
        BigDecimal difference = request.countedCashAmount().subtract(expectedCashAmount);

        AuthenticatedUser current = SecurityUtils.currentUser();
        CashClosing closing = CashClosing.builder()
                .branchId(branchId)
                .closingDate(targetDate)
                .countedCashAmount(request.countedCashAmount())
                .expectedCashAmount(expectedCashAmount)
                .difference(difference)
                .notes(request.notes())
                .closedBy(current.accountId())
                .closedAt(Instant.now())
                .build();
        CashClosing saved = cashClosingRepository.save(closing);

        log.info("[INFO] [END] closeCashRegister - branchId={}, date={}, expected={}, counted={}, difference={}",
                branchId, targetDate, expectedCashAmount, request.countedCashAmount(), difference);
        return saved;
    }

    /**
     * Lists every physical cash closing recorded for a single day at a
     * Branch, most recent first — the full same-day history, since closing
     * again never overwrites a prior entry (see {@link #closeCashRegister}).
     *
     * @param branchId the Branch id to search by
     * @param date     the calendar day to look up; {@code null} defaults to today
     * @return the matching closings, most recent first, possibly empty
     */
    @Transactional(readOnly = true)
    public List<CashClosingResponse> getCashClosingHistory(UUID branchId, LocalDate date) {
        LocalDate targetDate = date != null ? date : LocalDate.now(ZoneId.systemDefault());
        log.info("[INFO] [START] getCashClosingHistory - branchId={}, date={}", branchId, targetDate);
        List<CashClosingResponse> history = cashClosingRepository
                .findByBranchIdAndClosingDateOrderByClosedAtDesc(branchId, targetDate).stream()
                .map(cashClosingMapper::toResponse)
                .toList();
        log.info("[INFO] [END] getCashClosingHistory - branchId={}, date={}, count={}", branchId, targetDate, history.size());
        return history;
    }

    /**
     * Aggregates {@code COMPLETED} sales by Category within a date range:
     * total quantity sold and total revenue, ordered by revenue descending.
     *
     * @param branchId the Branch id to report on
     * @param from     first day of the range, inclusive
     * @param to       last day of the range, inclusive
     * @return the matching {@link CategorySalesReportItem}s, possibly empty
     * @throws BusinessRuleViolationException if {@code from} is after {@code to}
     */
    @Transactional(readOnly = true)
    public List<CategorySalesReportItem> getSalesByCategory(UUID branchId, LocalDate from, LocalDate to) {
        log.info("[INFO] [START] getSalesByCategory - branchId={}, from={}, to={}", branchId, from, to);
        validateRange(from, to);
        List<Sale> sales = loadCompletedSalesInRange(branchId, from, to);

        Map<UUID, BigDecimal> quantityByCategory = new HashMap<>();
        Map<UUID, BigDecimal> revenueByCategory = new HashMap<>();
        for (Sale sale : sales) {
            for (SaleItem item : saleItemRepository.findBySaleId(sale.getId())) {
                Product product = loadProduct(item.getProductId());
                quantityByCategory.merge(product.getCategoryId(), item.getQuantity(), BigDecimal::add);
                revenueByCategory.merge(product.getCategoryId(), item.getSubtotal(), BigDecimal::add);
            }
        }

        List<CategorySalesReportItem> results = quantityByCategory.keySet().stream()
                .map(categoryId -> new CategorySalesReportItem(
                        categoryId,
                        loadCategory(categoryId).getName(),
                        quantityByCategory.get(categoryId),
                        revenueByCategory.get(categoryId)))
                .sorted(Comparator.comparing(CategorySalesReportItem::totalRevenue).reversed())
                .toList();
        log.info("[INFO] [END] getSalesByCategory - branchId={}, categoryCount={}", branchId, results.size());
        return results;
    }

    /**
     * Ranks Products by total units sold (not revenue) within a date range,
     * descending — only {@code COMPLETED} sales are counted.
     *
     * @param branchId the Branch id to report on
     * @param from     first day of the range, inclusive
     * @param to       last day of the range, inclusive
     * @return the full ranking, possibly empty
     * @throws BusinessRuleViolationException if {@code from} is after {@code to}
     */
    @Transactional(readOnly = true)
    public List<TopProductReportItem> getTopProducts(UUID branchId, LocalDate from, LocalDate to) {
        log.info("[INFO] [START] getTopProducts - branchId={}, from={}, to={}", branchId, from, to);
        validateRange(from, to);
        List<Sale> sales = loadCompletedSalesInRange(branchId, from, to);

        Map<UUID, BigDecimal> quantityByProduct = new HashMap<>();
        for (Sale sale : sales) {
            for (SaleItem item : saleItemRepository.findBySaleId(sale.getId())) {
                quantityByProduct.merge(item.getProductId(), item.getQuantity(), BigDecimal::add);
            }
        }

        List<TopProductReportItem> results = quantityByProduct.entrySet().stream()
                .map(entry -> new TopProductReportItem(entry.getKey(), loadProduct(entry.getKey()).getName(), entry.getValue()))
                .sorted(Comparator.comparing(TopProductReportItem::totalQuantitySold).reversed())
                .toList();
        log.info("[INFO] [END] getTopProducts - branchId={}, productCount={}", branchId, results.size());
        return results;
    }

    /**
     * Ranks Clients by total amount spent within a date range, descending —
     * only {@code COMPLETED}, non-anonymous sales are counted.
     *
     * @param branchId the Branch id to report on
     * @param from     first day of the range, inclusive
     * @param to       last day of the range, inclusive
     * @return the full ranking, possibly empty
     * @throws BusinessRuleViolationException if {@code from} is after {@code to}
     */
    @Transactional(readOnly = true)
    public List<TopClientReportItem> getTopClients(UUID branchId, LocalDate from, LocalDate to) {
        log.info("[INFO] [START] getTopClients - branchId={}, from={}, to={}", branchId, from, to);
        validateRange(from, to);
        List<Sale> sales = loadCompletedSalesInRange(branchId, from, to).stream()
                .filter(sale -> sale.getClientId() != null)
                .toList();

        Map<UUID, BigDecimal> amountByClient = new HashMap<>();
        for (Sale sale : sales) {
            amountByClient.merge(sale.getClientId(), sale.getAmount(), BigDecimal::add);
        }

        List<TopClientReportItem> results = amountByClient.entrySet().stream()
                .map(entry -> {
                    Client client = clientRepository.findById(entry.getKey())
                            .orElseThrow(() -> {
                                log.error("[ERROR] [FAIL] getTopClients - client not found, clientId={}", entry.getKey());
                                return new ResourceNotFoundException("Client not found: " + entry.getKey());
                            });
                    String clientName = StringUtils.hasText(client.getFullName()) ? client.getFullName() : client.getWhatsappNumber();
                    return new TopClientReportItem(entry.getKey(), clientName, entry.getValue());
                })
                .sorted(Comparator.comparing(TopClientReportItem::totalAmountSpent).reversed())
                .toList();
        log.info("[INFO] [END] getTopClients - branchId={}, clientCount={}", branchId, results.size());
        return results;
    }

    /**
     * Totals billed (facturado) vs not billed within a date range, for
     * accounting purposes — unlike {@link #getCashRegisterReport}, this spans
     * any selectable period rather than a single day, and is not split by
     * payment method: it sums each Sale's final {@code amount} (which
     * already includes its recargo/descuento, if any), not raw payment
     * portions. Only {@code COMPLETED} sales are counted.
     *
     * @param branchId the Branch id to report on
     * @param from     first day of the range, inclusive
     * @param to       last day of the range, inclusive
     * @return the computed {@link InvoicedTotalsReportItem}
     * @throws BusinessRuleViolationException if {@code from} is after {@code to}
     */
    @Transactional(readOnly = true)
    public InvoicedTotalsReportItem getInvoicedTotals(UUID branchId, LocalDate from, LocalDate to) {
        log.info("[INFO] [START] getInvoicedTotals - branchId={}, from={}, to={}", branchId, from, to);
        validateRange(from, to);
        List<Sale> sales = loadCompletedSalesInRange(branchId, from, to);

        BigDecimal invoicedTotal = sales.stream()
                .filter(sale -> Boolean.TRUE.equals(sale.getFiscallyInvoiced()))
                .map(Sale::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal notInvoicedTotal = sales.stream()
                .filter(sale -> !Boolean.TRUE.equals(sale.getFiscallyInvoiced()))
                .map(Sale::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        log.info("[INFO] [END] getInvoicedTotals - branchId={}, invoicedTotal={}, notInvoicedTotal={}",
                branchId, invoicedTotal, notInvoicedTotal);
        return new InvoicedTotalsReportItem(from, to, invoicedTotal, notInvoicedTotal);
    }

    /**
     * Ranks sellers (Owner/Employee) by number of sales made within a date
     * range, descending — not by revenue — only {@code COMPLETED} sales are
     * counted.
     *
     * @param branchId the Branch id to report on
     * @param from     first day of the range, inclusive
     * @param to       last day of the range, inclusive
     * @return the full ranking, possibly empty
     * @throws BusinessRuleViolationException if {@code from} is after {@code to}
     */
    @Transactional(readOnly = true)
    public List<TopSellerReportItem> getTopSellers(UUID branchId, LocalDate from, LocalDate to) {
        log.info("[INFO] [START] getTopSellers - branchId={}, from={}, to={}", branchId, from, to);
        validateRange(from, to);
        List<Sale> sales = loadCompletedSalesInRange(branchId, from, to);

        Map<SellerKey, Long> countBySeller = new HashMap<>();
        for (Sale sale : sales) {
            SellerKey key = new SellerKey(sale.getSellerId(), sale.getSellerType());
            countBySeller.merge(key, 1L, Long::sum);
        }

        List<TopSellerReportItem> results = countBySeller.entrySet().stream()
                .map(entry -> new TopSellerReportItem(
                        entry.getKey().sellerId(),
                        entry.getKey().sellerType(),
                        resolveSellerName(entry.getKey().sellerId(), entry.getKey().sellerType()),
                        entry.getValue()))
                .sorted(Comparator.comparing(TopSellerReportItem::saleCount).reversed())
                .toList();
        log.info("[INFO] [END] getTopSellers - branchId={}, sellerCount={}", branchId, results.size());
        return results;
    }

    /**
     * Verifies a date range is well-formed.
     *
     * @param from first day of the range, inclusive
     * @param to   last day of the range, inclusive
     * @throws BusinessRuleViolationException if {@code from} is after {@code to}
     */
    private void validateRange(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            log.error("[ERROR] [FAIL] validateRange - from={} is after to={}", from, to);
            throw new BusinessRuleViolationException("from must not be after to");
        }
    }

    /**
     * Loads every {@code COMPLETED} Sale made at a Branch on a single
     * calendar day, in the JVM's default time zone.
     *
     * @param branchId the Branch id to search by
     * @param date     the calendar day to filter by
     * @return the matching Sales, possibly empty
     */
    private List<Sale> loadCompletedSalesForDate(UUID branchId, LocalDate date) {
        return saleRepository.findByBranchId(branchId).stream()
                .filter(sale -> sale.getStatus() == SaleStatus.COMPLETED)
                .filter(sale -> sale.getSaleDate().atZone(ZoneId.systemDefault()).toLocalDate().equals(date))
                .toList();
    }

    /**
     * Loads every {@code COMPLETED} Sale made at a Branch within a date
     * range (inclusive on both ends), in the JVM's default time zone.
     *
     * @param branchId the Branch id to search by
     * @param from     first day of the range, inclusive
     * @param to       last day of the range, inclusive
     * @return the matching Sales, possibly empty
     */
    private List<Sale> loadCompletedSalesInRange(UUID branchId, LocalDate from, LocalDate to) {
        return saleRepository.findByBranchId(branchId).stream()
                .filter(sale -> sale.getStatus() == SaleStatus.COMPLETED)
                .filter(sale -> {
                    LocalDate saleDate = sale.getSaleDate().atZone(ZoneId.systemDefault()).toLocalDate();
                    return !saleDate.isBefore(from) && !saleDate.isAfter(to);
                })
                .toList();
    }

    /**
     * Sums each Sale's payment portions into a total per {@link PaymentType},
     * split by whether the Sale each portion belongs to was
     * {@code fiscallyInvoiced}, initialized at {@code 0} for every type so
     * callers never have to guard against a missing key. These totals are
     * the raw {@code baseAmount}s the seller allocated to each method — a
     * Sale's recargo/descuento is not attributable to any one payment
     * portion, so it is never included here (see {@code Sale.feeAmount}).
     *
     * @param sales the Sales to aggregate payment portions for
     * @return a {@link PaymentTypeAmounts} for every {@link PaymentType}
     */
    private Map<PaymentType, PaymentTypeAmounts> computeTotalsByPaymentType(List<Sale> sales) {
        Map<PaymentType, BigDecimal> totals = new HashMap<>();
        Map<PaymentType, BigDecimal> invoiced = new HashMap<>();
        Map<PaymentType, BigDecimal> notInvoiced = new HashMap<>();
        for (PaymentType paymentType : PaymentType.values()) {
            totals.put(paymentType, BigDecimal.ZERO);
            invoiced.put(paymentType, BigDecimal.ZERO);
            notInvoiced.put(paymentType, BigDecimal.ZERO);
        }
        for (Sale sale : sales) {
            boolean isInvoiced = Boolean.TRUE.equals(sale.getFiscallyInvoiced());
            for (SalePaymentMethod payment : salePaymentMethodRepository.findBySaleId(sale.getId())) {
                BranchPaymentMethod branchPaymentMethod = loadBranchPaymentMethod(payment.getBranchPaymentMethodId());
                PaymentType paymentType = branchPaymentMethod.getPaymentType();
                totals.merge(paymentType, payment.getBaseAmount(), BigDecimal::add);
                if (isInvoiced) {
                    invoiced.merge(paymentType, payment.getBaseAmount(), BigDecimal::add);
                } else {
                    notInvoiced.merge(paymentType, payment.getBaseAmount(), BigDecimal::add);
                }
            }
        }
        Map<PaymentType, PaymentTypeAmounts> result = new HashMap<>();
        for (PaymentType paymentType : PaymentType.values()) {
            result.put(paymentType, new PaymentTypeAmounts(
                    totals.get(paymentType), invoiced.get(paymentType), notInvoiced.get(paymentType)));
        }
        return result;
    }

    /**
     * Collects every Sale with a manual adjustment on the report's day,
     * itemized rather than summed, ordered by sale time — lets the cashier
     * doing the physical till count see which sales had an adjustment and
     * why, before deciding whether it explains a difference in the count.
     *
     * @param sales the Sales to scan for adjustments
     * @return the itemized adjustments, ordered by sale date ascending, possibly empty
     */
    private List<SaleAdjustmentDetailResponse> computeAdjustments(List<Sale> sales) {
        return sales.stream()
                .filter(sale -> sale.getAdjustmentAmount() != null)
                .sorted(Comparator.comparing(Sale::getSaleDate))
                .map(sale -> new SaleAdjustmentDetailResponse(
                        sale.getId(), sale.getSaleDate(), sale.getAdjustmentAmount(), sale.getAdjustmentDescription()))
                .toList();
    }

    /**
     * Collects every {@code TRANSFER} payment portion across a set of Sales,
     * itemized rather than summed, for cross-checking against a home banking
     * statement.
     *
     * @param sales the Sales to collect transfer payments from
     * @return the itemized transfers, possibly empty
     */
    private List<TransferDetailResponse> computeTransfers(List<Sale> sales) {
        List<TransferDetailResponse> transfers = new ArrayList<>();
        for (Sale sale : sales) {
            for (SalePaymentMethod payment : salePaymentMethodRepository.findBySaleId(sale.getId())) {
                BranchPaymentMethod branchPaymentMethod = loadBranchPaymentMethod(payment.getBranchPaymentMethodId());
                if (branchPaymentMethod.getPaymentType() == PaymentType.TRANSFER) {
                    transfers.add(new TransferDetailResponse(sale.getId(), payment.getBaseAmount(), payment.getReferenceName()));
                }
            }
        }
        return transfers;
    }

    /**
     * Resolves a seller's display name from {@code Owner.fullName} or
     * {@code Employee.fullName}, depending on {@code sellerType}.
     *
     * @param sellerId   resolves to {@code Owner.id} or {@code Employee.id} depending on {@code sellerType}
     * @param sellerType whether the seller is the Branch's Owner or an Employee
     * @return the seller's display name
     * @throws ResourceNotFoundException if no matching Owner/Employee exists
     */
    private String resolveSellerName(UUID sellerId, SellerType sellerType) {
        if (sellerType == SellerType.OWNER) {
            return ownerRepository.findById(sellerId)
                    .map(Owner::getFullName)
                    .orElseThrow(() -> {
                        log.error("[ERROR] [FAIL] resolveSellerName - owner not found, sellerId={}", sellerId);
                        return new ResourceNotFoundException("Owner not found: " + sellerId);
                    });
        }
        return employeeRepository.findById(sellerId)
                .map(Employee::getFullName)
                .orElseThrow(() -> {
                    log.error("[ERROR] [FAIL] resolveSellerName - employee not found, sellerId={}", sellerId);
                    return new ResourceNotFoundException("Employee not found: " + sellerId);
                });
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
}
