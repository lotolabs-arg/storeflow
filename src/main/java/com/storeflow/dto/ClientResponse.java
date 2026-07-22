package com.storeflow.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Read-only representation of a {@link com.storeflow.model.Client}.
 *
 * @param id                   Client identifier.
 * @param branchId             Branch this Client belongs to.
 * @param whatsappNumber       WhatsApp contact number; the unification key.
 * @param fullName             customer's full name.
 * @param clientDNI            national ID number, if collected.
 * @param currentAccountAmount current outstanding balance on the running tab.
 * @param currentAccountLimit  maximum allowed running-tab balance; {@code null} means no limit.
 * @param hasCurrentAccount    whether this Client is allowed to buy on a running tab.
 * @param createdAt            timestamp the Client was created.
 */
public record ClientResponse(
        UUID id,
        UUID branchId,
        String whatsappNumber,
        String fullName,
        String clientDNI,
        BigDecimal currentAccountAmount,
        BigDecimal currentAccountLimit,
        Boolean hasCurrentAccount,
        Instant createdAt
) {
}
