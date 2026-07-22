package com.storeflow.dto;

import com.storeflow.model.PaymentType;
import com.storeflow.model.SaleStatus;
import com.storeflow.model.SellerType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Read-only representation of a {@link com.storeflow.model.Sale}, including
 * its line items and payment portions.
 *
 * @param id                    Sale identifier.
 * @param branchId              Branch this sale was made at.
 * @param sellerType            whether the seller was the Owner or an Employee.
 * @param sellerId              resolves to {@code Owner.id} or {@code Employee.id} depending on {@code sellerType}.
 * @param sellerName            the seller's {@code fullName}, resolved from {@code Owner}/{@code Employee} by {@code SaleController}.
 * @param clientId              the Client billed for this sale; {@code null} means anonymous.
 * @param amount                final total charged — {@code productSubtotal + adjustmentAmount ± feeAmount}.
 * @param adjustmentAmount      manual fixed correction applied to the product subtotal, if any.
 * @param adjustmentDescription justification for {@code adjustmentAmount}, if any.
 * @param feePaymentType        the payment method whose configuration produced {@code feeAmount}, if any.
 * @param feePercentage         the percentage applied, if any.
 * @param feeIsSurcharge        {@code true} = recargo, {@code false} = descuento, {@code null} = no fee applied.
 * @param feeAmount             the sale's single recargo/descuento in pesos, if any — a pure percentage of the product subtotal, independent of how payments were split.
 * @param fiscallyInvoiced      whether this sale was fiscally invoiced.
 * @param saleDate              timestamp the sale was made.
 * @param status                lifecycle status.
 * @param cancelledBy           who cancelled this sale, if it was cancelled.
 * @param items                 the sale's line items.
 * @param payments              the sale's payment portions.
 */
public record SaleResponse(
        UUID id,
        UUID branchId,
        SellerType sellerType,
        UUID sellerId,
        String sellerName,
        UUID clientId,
        BigDecimal amount,
        BigDecimal adjustmentAmount,
        String adjustmentDescription,
        PaymentType feePaymentType,
        BigDecimal feePercentage,
        Boolean feeIsSurcharge,
        BigDecimal feeAmount,
        Boolean fiscallyInvoiced,
        Instant saleDate,
        SaleStatus status,
        UUID cancelledBy,
        List<SaleItemResponse> items,
        List<SalePaymentMethodResponse> payments
) {
}
