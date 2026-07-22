package com.storeflow.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Daily cash-register report ("arqueo") for a Branch: totals collected
 * through each payment method between 00:00 and 23:59 local time on
 * {@code date}, an itemized transfer list, every sale-level adjustment made
 * that day, and — if one was recorded — the physical cash count for that day.
 * <p>
 * Always computed live from {@link com.storeflow.model.Sale} data; never
 * blocks or depends on {@code closing} being present.
 *
 * @param date              the calendar day this report covers.
 * @param totalsByPaymentType totals for each payment method used that day.
 * @param transfers         itemized {@code TRANSFER} payments made that day.
 * @param adjustments       itemized manual adjustments made on sales that day, ordered by sale date ascending.
 * @param closing           the recorded physical cash count for that day, or {@code null} if none was recorded yet.
 */
public record CashRegisterReportResponse(
        LocalDate date,
        List<PaymentTypeTotalResponse> totalsByPaymentType,
        List<TransferDetailResponse> transfers,
        List<SaleAdjustmentDetailResponse> adjustments,
        CashClosingResponse closing
) {
}
