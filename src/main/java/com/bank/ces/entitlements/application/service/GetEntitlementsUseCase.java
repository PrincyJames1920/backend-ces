package com.bank.ces.entitlements.application.service;

import com.bank.ces.entitlements.application.dto.EntitlementResponse;
import com.bank.ces.entitlements.application.dto.EntitlementSearchQuery;
import com.bank.ces.entitlements.application.dto.PagedEntitlementResponse;
import com.bank.ces.entitlements.domain.exception.ValidationException;
import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.domain.repository.EntitlementRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Use case for listing, searching, filtering, sorting, and paging entitlements within the caller's
 * held client scope.
 */
public class GetEntitlementsUseCase {

  private static final int MIN_PAGE_SIZE = 1;
  private static final int MAX_PAGE_SIZE = 100;

  private static final Comparator<Entitlement> DEFAULT_TIE_BREAKER =
      Comparator.comparing(Entitlement::client, String.CASE_INSENSITIVE_ORDER)
          .thenComparing(Entitlement::accountNumber, String.CASE_INSENSITIVE_ORDER);

  private static final Map<String, Comparator<Entitlement>> SORT_COMPARATORS =
      Map.of(
          "client",
          Comparator.comparing(Entitlement::client, String.CASE_INSENSITIVE_ORDER),
          "accountNumber",
          Comparator.comparing(Entitlement::accountNumber, String.CASE_INSENSITIVE_ORDER),
          "channel",
          Comparator.comparing(Entitlement::channel, String.CASE_INSENSITIVE_ORDER),
          "productEligibility",
          Comparator.comparing(
              e -> String.join(",", e.productEligibility()), String.CASE_INSENSITIVE_ORDER),
          "paymentType",
          Comparator.comparing(e -> e.paymentType().name(), String.CASE_INSENSITIVE_ORDER),
          "perTxnLimit",
          Comparator.comparing(Entitlement::perTxnLimit),
          "dailyLimit",
          Comparator.comparing(Entitlement::dailyLimit),
          "deploymentId",
          Comparator.comparing(
              Entitlement::deploymentId, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));

  private final EntitlementRepository entitlementRepository;

  /**
   * Constructs the use case with the required entitlement repository.
   *
   * @param entitlementRepository entitlement repository
   */
  public GetEntitlementsUseCase(EntitlementRepository entitlementRepository) {
    this.entitlementRepository = entitlementRepository;
  }

  /**
   * Executes the client-scoped directory query, sorting before pagination.
   *
   * @param query search, filter, sort, and paging parameters
   * @param heldClients client organizations accessible to the authenticated caller
   * @return paginated entitlement response
   */
  public PagedEntitlementResponse execute(EntitlementSearchQuery query, List<String> heldClients) {
    if (query == null) {
      throw new ValidationException("Search query is required");
    }
    validatePaging(query.page(), query.size());
    Comparator<Entitlement> comparator = resolveComparator(query.sort());

    if (heldClients == null || heldClients.isEmpty()) {
      return new PagedEntitlementResponse(List.of(), 0, 0, query.page(), query.size());
    }

    List<Entitlement> filtered =
        entitlementRepository.findAll().stream()
            .filter(e -> isHeldClient(e.client(), heldClients))
            .filter(e -> matchesSearch(e, query.search()))
            .filter(e -> matchesOptionalExact(e.client(), query.client()))
            .filter(e -> matchesOptionalExact(e.channel(), query.channel()))
            .filter(e -> matchesOptionalExact(e.paymentType().name(), query.paymentType()))
            .sorted(comparator)
            .toList();

    long totalElements = filtered.size();
    int totalPages =
        totalElements == 0 ? 0 : (int) ((totalElements + query.size() - 1) / query.size());
    int fromIndex = query.page() * query.size();

    List<EntitlementResponse> content;
    if (fromIndex >= filtered.size()) {
      content = List.of();
    } else {
      int toIndex = Math.min(fromIndex + query.size(), filtered.size());
      content =
          filtered.subList(fromIndex, toIndex).stream().map(EntitlementResponse::from).toList();
    }

    return new PagedEntitlementResponse(
        content, totalElements, totalPages, query.page(), query.size());
  }

  private void validatePaging(int page, int size) {
    if (page < 0) {
      throw new ValidationException("Page index must be greater than or equal to 0");
    }
    if (size < MIN_PAGE_SIZE || size > MAX_PAGE_SIZE) {
      throw new ValidationException("Page size must be between 1 and 100");
    }
  }

  private Comparator<Entitlement> resolveComparator(String sort) {
    if (sort == null || sort.isBlank()) {
      return DEFAULT_TIE_BREAKER;
    }

    String[] parts = sort.trim().split(",", -1);
    if (parts.length > 2 || parts[0].isBlank()) {
      throw new ValidationException("Invalid sort field");
    }

    String field = parts[0].trim();
    Comparator<Entitlement> primary = SORT_COMPARATORS.get(field);
    if (primary == null) {
      throw new ValidationException("Invalid sort field");
    }

    boolean descending = false;
    if (parts.length == 2) {
      String direction = parts[1].trim().toLowerCase(Locale.ROOT);
      if ("desc".equals(direction)) {
        descending = true;
      } else if (!"asc".equals(direction)) {
        throw new ValidationException("Invalid sort field");
      }
    }

    Comparator<Entitlement> ordered = descending ? primary.reversed() : primary;
    return ordered.thenComparing(DEFAULT_TIE_BREAKER);
  }

  private boolean isHeldClient(String client, List<String> heldClients) {
    return heldClients.stream().anyMatch(held -> held.equalsIgnoreCase(client));
  }

  private boolean matchesSearch(Entitlement entitlement, String search) {
    if (search == null || search.isBlank()) {
      return true;
    }
    String needle = search.trim().toLowerCase(Locale.ROOT);
    return entitlement.accountNumber().toLowerCase(Locale.ROOT).contains(needle)
        || entitlement.client().toLowerCase(Locale.ROOT).contains(needle);
  }

  private boolean matchesOptionalExact(String actual, String filter) {
    if (filter == null || filter.isBlank()) {
      return true;
    }
    return actual.equalsIgnoreCase(filter.trim());
  }
}
