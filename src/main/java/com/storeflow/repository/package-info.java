/**
 * Spring Data JPA repositories, one per entity in {@link com.storeflow.model}.
 * <p>
 * Every finder method that touches tenant-scoped data must be explicitly filtered
 * by {@code branchId} — there is no automatic tenant filtering at this layer.
 */
package com.storeflow.repository;
