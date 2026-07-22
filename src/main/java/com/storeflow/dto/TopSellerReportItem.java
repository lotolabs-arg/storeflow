package com.storeflow.dto;

import com.storeflow.model.SellerType;

import java.util.UUID;

/**
 * A single seller's ranking entry in the "vendedor que más vendió" report,
 * ranked by number of sales made — not revenue. Ordered by {@code saleCount}
 * descending; only {@code COMPLETED} Sales are counted.
 *
 * @param sellerId   resolves to {@code Owner.id} or {@code Employee.id} depending on {@code sellerType}.
 * @param sellerType whether the seller is the Branch's Owner or an Employee.
 * @param sellerName display name of the seller.
 * @param saleCount  number of {@code COMPLETED} Sales made by this seller in the range.
 */
public record TopSellerReportItem(
        UUID sellerId,
        SellerType sellerType,
        String sellerName,
        long saleCount
) {
}
