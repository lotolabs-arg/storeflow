package com.storeflow.controller;

import com.storeflow.dto.CashClosingRequest;
import com.storeflow.dto.CashClosingResponse;
import com.storeflow.dto.CashRegisterReportResponse;
import com.storeflow.dto.CategorySalesReportItem;
import com.storeflow.dto.InvoicedTotalsReportItem;
import com.storeflow.dto.TopClientReportItem;
import com.storeflow.dto.TopProductReportItem;
import com.storeflow.dto.TopSellerReportItem;
import com.storeflow.mapper.CashClosingMapper;
import com.storeflow.model.CashClosing;
import com.storeflow.service.ReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * REST endpoints for reporting: the daily cash-register report ("arqueo")
 * with its optional physical cash closing, sales aggregated by Category, and
 * rankings of top Products/Clients/Sellers.
 * <p>
 * Every endpoint here is scoped by {@code branchId} in the URL, so access is
 * enforced directly via {@code @PreAuthorize} without needing a
 * service-layer ownership check.
 */
@Slf4j
@RestController
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;
    private final CashClosingMapper cashClosingMapper;

    /**
     * Builds the daily cash-register report for a Branch. SUPER_ADMIN, or
     * any OWNER/EMPLOYEE of that same branch — the report is read-only for
     * every role; only {@link #closeCashRegister} lets an EMPLOYEE record
     * the physical count.
     *
     * @param branchId the Branch id to report on
     * @param date     optional calendar day; defaults to today
     * @return {@code 200 OK} with the composed report
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or #branchId == authentication.principal.branchId()")
    @GetMapping("/api/branches/{branchId}/reports/cash-register")
    public ResponseEntity<CashRegisterReportResponse> getCashRegisterReport(
            @PathVariable UUID branchId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        log.info("[INFO] [START] GET /api/branches/{}/reports/cash-register - date={}", branchId, date);
        CashRegisterReportResponse report = reportService.getCashRegisterReport(branchId, date);
        log.info("[INFO] [END] GET /api/branches/{}/reports/cash-register - date={}", branchId, report.date());
        return ResponseEntity.ok(report);
    }

    /**
     * Records the physical cash count for a day at a Branch. Any
     * SUPER_ADMIN, OWNER or EMPLOYEE of that same branch — this is the
     * cashier's end-of-day action, and never blocks or gates any sale.
     *
     * @param branchId the Branch id to record the closing for
     * @param request  the counted cash amount, optional notes, and optional day
     * @return {@code 200 OK} with the recorded closing
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or ((hasRole('OWNER') or hasRole('EMPLOYEE')) and #branchId == authentication.principal.branchId())")
    @PostMapping("/api/branches/{branchId}/reports/cash-register/close")
    public ResponseEntity<CashClosingResponse> closeCashRegister(@PathVariable UUID branchId, @Valid @RequestBody CashClosingRequest request) {
        log.info("[INFO] [START] POST /api/branches/{}/reports/cash-register/close - countedCashAmount={}", branchId, request.countedCashAmount());
        CashClosing closing = reportService.closeCashRegister(branchId, request);
        log.info("[INFO] [END] POST /api/branches/{}/reports/cash-register/close - difference={}", branchId, closing.getDifference());
        return ResponseEntity.ok(cashClosingMapper.toResponse(closing));
    }

    /**
     * Lists every physical cash closing recorded for a single day at a
     * Branch, most recent first — the full same-day history. Same access
     * rule as {@link #getCashRegisterReport}.
     *
     * @param branchId the Branch id to look up
     * @param date     optional calendar day; defaults to today
     * @return {@code 200 OK} with the matching closings, most recent first
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or #branchId == authentication.principal.branchId()")
    @GetMapping("/api/branches/{branchId}/reports/cash-register/history")
    public ResponseEntity<List<CashClosingResponse>> getCashClosingHistory(
            @PathVariable UUID branchId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        log.info("[INFO] [START] GET /api/branches/{}/reports/cash-register/history - date={}", branchId, date);
        List<CashClosingResponse> history = reportService.getCashClosingHistory(branchId, date);
        log.info("[INFO] [END] GET /api/branches/{}/reports/cash-register/history - count={}", branchId, history.size());
        return ResponseEntity.ok(history);
    }

    /**
     * Aggregates sales by Category within a date range. SUPER_ADMIN, or the
     * Owner of that same branch.
     *
     * @param branchId the Branch id to report on
     * @param from     first day of the range, inclusive
     * @param to       last day of the range, inclusive
     * @return {@code 200 OK} with the matching Categories, ordered by revenue descending
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or (hasRole('OWNER') and #branchId == authentication.principal.branchId())")
    @GetMapping("/api/branches/{branchId}/reports/sales-by-category")
    public ResponseEntity<List<CategorySalesReportItem>> getSalesByCategory(
            @PathVariable UUID branchId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        log.info("[INFO] [START] GET /api/branches/{}/reports/sales-by-category - from={}, to={}", branchId, from, to);
        List<CategorySalesReportItem> report = reportService.getSalesByCategory(branchId, from, to);
        log.info("[INFO] [END] GET /api/branches/{}/reports/sales-by-category - categoryCount={}", branchId, report.size());
        return ResponseEntity.ok(report);
    }

    /**
     * Totals billed (facturado) vs not billed within a selectable date range,
     * for accounting purposes. SUPER_ADMIN, or the Owner of that same branch.
     *
     * @param branchId the Branch id to report on
     * @param from     first day of the range, inclusive
     * @param to       last day of the range, inclusive
     * @return {@code 200 OK} with the computed totals
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or (hasRole('OWNER') and #branchId == authentication.principal.branchId())")
    @GetMapping("/api/branches/{branchId}/reports/invoiced-totals")
    public ResponseEntity<InvoicedTotalsReportItem> getInvoicedTotals(
            @PathVariable UUID branchId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        log.info("[INFO] [START] GET /api/branches/{}/reports/invoiced-totals - from={}, to={}", branchId, from, to);
        InvoicedTotalsReportItem report = reportService.getInvoicedTotals(branchId, from, to);
        log.info("[INFO] [END] GET /api/branches/{}/reports/invoiced-totals - invoicedTotal={}, notInvoicedTotal={}",
                branchId, report.invoicedTotal(), report.notInvoicedTotal());
        return ResponseEntity.ok(report);
    }

    /**
     * Ranks Products by units sold within a date range. SUPER_ADMIN, or the
     * Owner of that same branch.
     *
     * @param branchId the Branch id to report on
     * @param from     first day of the range, inclusive
     * @param to       last day of the range, inclusive
     * @return {@code 200 OK} with the full ranking, ordered by units sold descending
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or (hasRole('OWNER') and #branchId == authentication.principal.branchId())")
    @GetMapping("/api/branches/{branchId}/reports/top-products")
    public ResponseEntity<List<TopProductReportItem>> getTopProducts(
            @PathVariable UUID branchId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        log.info("[INFO] [START] GET /api/branches/{}/reports/top-products - from={}, to={}", branchId, from, to);
        List<TopProductReportItem> report = reportService.getTopProducts(branchId, from, to);
        log.info("[INFO] [END] GET /api/branches/{}/reports/top-products - productCount={}", branchId, report.size());
        return ResponseEntity.ok(report);
    }

    /**
     * Ranks Clients by total amount spent within a date range. SUPER_ADMIN,
     * or the Owner of that same branch.
     *
     * @param branchId the Branch id to report on
     * @param from     first day of the range, inclusive
     * @param to       last day of the range, inclusive
     * @return {@code 200 OK} with the full ranking, ordered by amount spent descending
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or (hasRole('OWNER') and #branchId == authentication.principal.branchId())")
    @GetMapping("/api/branches/{branchId}/reports/top-clients")
    public ResponseEntity<List<TopClientReportItem>> getTopClients(
            @PathVariable UUID branchId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        log.info("[INFO] [START] GET /api/branches/{}/reports/top-clients - from={}, to={}", branchId, from, to);
        List<TopClientReportItem> report = reportService.getTopClients(branchId, from, to);
        log.info("[INFO] [END] GET /api/branches/{}/reports/top-clients - clientCount={}", branchId, report.size());
        return ResponseEntity.ok(report);
    }

    /**
     * Ranks sellers by number of sales made within a date range.
     * SUPER_ADMIN, or the Owner of that same branch.
     *
     * @param branchId the Branch id to report on
     * @param from     first day of the range, inclusive
     * @param to       last day of the range, inclusive
     * @return {@code 200 OK} with the full ranking, ordered by sale count descending
     */
    @PreAuthorize("hasRole('SUPER_ADMIN') or (hasRole('OWNER') and #branchId == authentication.principal.branchId())")
    @GetMapping("/api/branches/{branchId}/reports/top-sellers")
    public ResponseEntity<List<TopSellerReportItem>> getTopSellers(
            @PathVariable UUID branchId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        log.info("[INFO] [START] GET /api/branches/{}/reports/top-sellers - from={}, to={}", branchId, from, to);
        List<TopSellerReportItem> report = reportService.getTopSellers(branchId, from, to);
        log.info("[INFO] [END] GET /api/branches/{}/reports/top-sellers - sellerCount={}", branchId, report.size());
        return ResponseEntity.ok(report);
    }
}
