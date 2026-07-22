package com.storeflow.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Totals billed (facturado) vs not billed within a date range, for
 * accounting purposes — unlike the daily cash-register report, this looks at
 * {@code COMPLETED} sales over any selectable period, not just a single day,
 * and is not split by payment method: it uses each Sale's final
 * {@code amount} (which already includes its recargo/descuento, if any), not
 * the raw payment portions.
 *
 * @param from             first day of the range, inclusive.
 * @param to               last day of the range, inclusive.
 * @param invoicedTotal    sum of {@code Sale.amount} for sales where {@code fiscallyInvoiced} is {@code true}.
 * @param notInvoicedTotal sum of {@code Sale.amount} for sales where {@code fiscallyInvoiced} is {@code false}.
 */
public record InvoicedTotalsReportItem(
        LocalDate from,
        LocalDate to,
        BigDecimal invoicedTotal,
        BigDecimal notInvoicedTotal
) {
}
