package com.storeflow.dto;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request payload to record the physical cash count for a day at a Branch.
 * Recording a closing never blocks or gates any sale — it is purely
 * informational, and can be recorded for any day, not only today.
 *
 * @param closingDate       the calendar day this closing covers; {@code null} defaults to today.
 * @param countedCashAmount physical cash amount actually counted.
 * @param notes             optional free-text note (e.g. explaining a discrepancy).
 */
public record CashClosingRequest(

        LocalDate closingDate,

        @NotNull(message = "countedCashAmount is required")
        BigDecimal countedCashAmount,

        String notes
) {
}
