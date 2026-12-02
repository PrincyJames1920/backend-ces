package com.bank.ces.entitlements.application.service;

import com.bank.ces.entitlements.application.dto.EntitlementResponse;
import com.bank.ces.entitlements.application.dto.EntitlementSearchQuery;
import com.bank.ces.entitlements.application.dto.PagedEntitlementResponse;
import com.bank.ces.entitlements.domain.exception.ValidationException;
import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.domain.repository.EntitlementRepository;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * Use case for listing, searching, filtering, sorting, and paging entitlements within the caller's
 * held client scope.
 */
public class GetEntitlementsUseCase {

  private static final int MIN_PAGE_SIZE = 1;
  private static final int MAX_PAGE_SIZE = 100;

  private static final Comparator<Entitlement> DEFAULT_TIE_BREAKER =
      Comparator.comparing(Entitlement::client, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
          .thenComparing(
              Entitlement::accountNumber, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));

  private static final Map<String, Function<Entitlement, String>> STRING_EXTRACTORS =
      Map.of(
          "client",
          Entitlement::client,
          "accountNumber",
          Entitlement::accountNumber,
          "channel",
          Entitlement::channel,
          "productEligibility",
          e -> e.productEligibility() == null ? "" : String.join(",", e.productEligibility()),
          "paymentType",
          e -> e.paymentType() == null ? null : e.paymentType().name(),
          "deploymentId",
          Entitlement::deploymentId);

  private static final Map<String, Function<Entitlement, BigDecimal>> DECIMAL_EXTRACTORS =
      Map.of(
          "perTxnLimit", Entitlement::perTxnLimit,
          "dailyLimit", Entitlement::dailyLimit);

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
            .filter(
                e ->
                    matchesOptionalExact(
                        e.paymentType() == null ? null : e.paymentType().name(),
                        query.paymentType()))
            .sorted(comparator)
            .toList();

    long totalElements = filtered.size();
    int totalPages =
        totalElements == 0 ? 0 : (int) ((totalElements + query.size() - 1) / query.size());
    long fromIndex = (long) query.page() * query.size();

    List<EntitlementResponse> content;
    if (fromIndex >= filtered.size()) {
      content = List.of();
    } else {
      int start = (int) fromIndex;
      int toIndex = Math.min(start + query.size(), filtered.size());
      content = filtered.subList(start, toIndex).stream().map(EntitlementResponse::from).toList();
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
    boolean descending = false;
    if (parts.length == 2) {
      String direction = parts[1].trim().toLowerCase(Locale.ROOT);
      if ("desc".equals(direction)) {
        descending = true;
      } else if (!"asc".equals(direction)) {
        throw new ValidationException("Invalid sort field");
      }
    }

    Comparator<Entitlement> primary = buildPrimaryComparator(field, descending);
    if (primary == null) {
      throw new ValidationException("Invalid sort field");
    }

    return primary.thenComparing(DEFAULT_TIE_BREAKER);
  }

  private Comparator<Entitlement> buildPrimaryComparator(String field, boolean descending) {
    Function<Entitlement, String> stringExtractor = STRING_EXTRACTORS.get(field);
    if (stringExtractor != null) {
      Comparator<String> order =
          descending ? String.CASE_INSENSITIVE_ORDER.reversed() : String.CASE_INSENSITIVE_ORDER;
      return Comparator.comparing(stringExtractor, Comparator.nullsLast(order));
    }

    Function<Entitlement, BigDecimal> decimalExtractor = DECIMAL_EXTRACTORS.get(field);
    if (decimalExtractor != null) {
      Comparator<BigDecimal> order =
          descending ? Comparator.reverseOrder() : Comparator.naturalOrder();
      return Comparator.comparing(decimalExtractor, Comparator.nullsLast(order));
    }

    return null;
  }

  private boolean isHeldClient(String client, List<String> heldClients) {
    if (client == null) {
      return false;
    }
    return heldClients.stream().anyMatch(held -> held != null && held.equalsIgnoreCase(client));
  }

  private boolean matchesSearch(Entitlement entitlement, String search) {
    if (search == null || search.isBlank()) {
      return true;
    }
    String needle = search.trim().toLowerCase(Locale.ROOT);
    boolean matchesAccount =
        entitlement.accountNumber() != null
            && entitlement.accountNumber().toLowerCase(Locale.ROOT).contains(needle);
    boolean matchesClient =
        entitlement.client() != null
            && entitlement.client().toLowerCase(Locale.ROOT).contains(needle);
    return matchesAccount || matchesClient;
  }

  private boolean matchesOptionalExact(String actual, String filter) {
    if (filter == null || filter.isBlank()) {
      return true;
    }
    if (actual == null) {
      return false;
    }
    return actual.equalsIgnoreCase(filter.trim());
  }
}
