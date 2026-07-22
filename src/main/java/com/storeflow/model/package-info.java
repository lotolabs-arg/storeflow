/**
 * JPA entities and domain enums for StoreFlow.
 * <p>
 * This package holds every persistent entity in the system as a plain, self-contained
 * class — no per-context subpackages, no base/abstract entity hierarchy. Each entity
 * declares its own {@code id}, timestamps and (where applicable) {@code @Version} field
 * directly, favoring explicitness over shared inheritance.
 */
package com.storeflow.model;
