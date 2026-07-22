package com.storeflow.dto;

import com.storeflow.model.PaymentType;

import java.math.BigDecimal;

/**
 * Total amount collected through a single {@link PaymentType} on a given day,
 * part of a {@link CashRegisterReportResponse}, split by whether the Sale
 * that portion belongs to was {@code fiscallyInvoiced} or not —
 * {@code invoicedAmount + notInvoicedAmount} always equals {@code totalAmount}.
 *
 * @param paymentType      the payment method this total is for.
 * @param totalAmount      sum of {@code SalePaymentMethod.baseAmount} for that payment method on that day, {@code COMPLETED} sales only.
 * @param invoicedAmount   the portion of {@code totalAmount} that belongs to a {@code fiscallyInvoiced} Sale.
 * @param notInvoicedAmount the portion of {@code totalAmount} that belongs to a Sale that was not {@code fiscallyInvoiced}.
 */
public record PaymentTypeTotalResponse(
        PaymentType paymentType,
        BigDecimal totalAmount,
        BigDecimal invoicedAmount,
        BigDecimal notInvoicedAmount
) {
}
