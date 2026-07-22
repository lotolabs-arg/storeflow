/**
 * Request and response DTOs exchanged with REST clients.
 * <p>
 * Entities in {@link com.storeflow.model} never leave this application directly —
 * every controller method reads a request DTO and returns a response DTO, translated
 * via {@link com.storeflow.mapper}.
 */
package com.storeflow.dto;
