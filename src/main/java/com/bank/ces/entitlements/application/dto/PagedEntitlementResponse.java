package com.bank.ces.entitlements.application.dto;

import java.util.List;

/**
 * Paginated response container for entitlement directory queries.
 *
 * @param content page items
 * @param totalElements total matching records across all pages
 * @param totalPages total number of pages
 * @param number zero-based current page index
 * @param size requested page size
 */
public record PagedEntitlementResponse(
    List<EntitlementResponse> content, long totalElements, int totalPages, int number, int size) {

  /** Creates an immutable PagedEntitlementResponse with a defensive copy of content. */
  public PagedEntitlementResponse {
    content = content == null ? List.of() : List.copyOf(content);
  }
}
