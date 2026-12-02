package com.bank.ces.entitlements.application.service;

import com.bank.ces.entitlements.application.dto.ReportQuery;
import com.bank.ces.entitlements.application.dto.ReportResponse;
import com.bank.ces.entitlements.application.dto.ReportResponse.AuditLogItem;
import com.bank.ces.entitlements.application.dto.ReportResponse.DailyCheck;
import com.bank.ces.entitlements.application.dto.ReportResponse.Metrics;
import com.bank.ces.entitlements.domain.exception.ValidationException;
import com.bank.ces.entitlements.domain.model.AuditEvent;
import com.bank.ces.entitlements.domain.model.AuditEventType;
import com.bank.ces.entitlements.domain.repository.AuditRepository;
import com.bank.ces.entitlements.domain.repository.EntitlementRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Use case for the Audit &amp; Reports screen. Scopes audit events to the caller (held-client
 * operational events plus the caller's own sign-in and sign-out events), applies date and filter
 * parameters, and compiles metrics, daily check buckets, and a paged newest-first audit log.
 */
public class GetReportsUseCase {

  private static final String PRESET_TODAY = "today";
  private static final String PRESET_7D = "7d";
  private static final String PRESET_30D = "30d";
  private static final int DEFAULT_WINDOW_DAYS = 7;
  private static final int MIN_PAGE_SIZE = 1;
  private static final int MAX_PAGE_SIZE = 100;
  private static final int MAX_WINDOW_DAYS = 366;
  private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

  private final AuditRepository auditRepository;
  private final EntitlementRepository entitlementRepository;
  private final Clock clock;

  /**
   * Constructs the use case.
   *
   * @param auditRepository append-only audit repository
   * @param entitlementRepository entitlement repository used for the active entitlement count
   * @param clock injected time provider defining "today" and the local time zone
   */
  public GetReportsUseCase(
      AuditRepository auditRepository, EntitlementRepository entitlementRepository, Clock clock) {
    this.auditRepository = auditRepository;
    this.entitlementRepository = entitlementRepository;
    this.clock = clock;
  }

  /**
   * Executes the scoped, filtered report query.
   *
   * @param query date range, filters, and paging parameters
   * @param heldClients client organizations held by the authenticated caller
   * @param actorDisplayName display name of the authenticated caller, used to scope sign-in rows
   * @return composite report response
   * @throws ValidationException if a date, filter, or paging parameter is invalid
   */
  public ReportResponse execute(
      ReportQuery query, List<String> heldClients, String actorDisplayName) {
    if (query == null) {
      throw new ValidationException("Report query is required");
    }
    validatePaging(query.page(), query.size());

    LocalDate today = LocalDate.now(clock);
    DateWindow window = resolveWindow(query, today);
    AuditEventType eventType = parseEventType(query.eventType());
    String clientFilter = normalize(query.client());
    String accountFilter = normalize(query.account());
    List<String> clients = heldClients == null ? List.of() : heldClients;
    ZoneId zone = clock.getZone();

    List<AuditEvent> scoped =
        auditRepository.findAll().stream()
            .filter(event -> isInWindow(event, window, zone))
            .filter(event -> isVisibleTo(event, clients, actorDisplayName))
            .filter(event -> eventType == null || event.eventType() == eventType)
            .filter(
                event -> clientFilter == null || clientFilter.equalsIgnoreCase(event.clientId()))
            .filter(event -> accountFilter == null || accountFilter.equals(event.accountNumber()))
            .toList();

    List<AuditEvent> checks =
        scoped.stream().filter(event -> event.eventType() == AuditEventType.CHECK).toList();
    long allowed = checks.stream().filter(GetReportsUseCase::isAllowedResult).count();
    long denied = checks.stream().filter(GetReportsUseCase::isDeniedResult).count();
    long limitChanges =
        scoped.stream()
            .filter(
                event ->
                    event.eventType() == AuditEventType.CREATE
                        || event.eventType() == AuditEventType.EDIT)
            .count();
    long activeEntitlements = countActiveEntitlements(clients, clientFilter, accountFilter);
    long totalChecks = checks.size();

    Metrics metrics =
        new Metrics(
            totalChecks,
            allowed,
            denied,
            rate(allowed, totalChecks),
            rate(denied, totalChecks),
            limitChanges,
            activeEntitlements);

    List<AuditEvent> newestFirst =
        scoped.stream()
            .sorted(
                Comparator.comparing(AuditEvent::timestamp)
                    .thenComparing(AuditEvent::id)
                    .reversed())
            .toList();
    List<AuditLogItem> auditLog = pageOf(newestFirst, query.page(), query.size());

    return new ReportResponse(
        metrics, buildDailyChecks(checks, window, zone), auditLog, newestFirst.size());
  }

  private void validatePaging(int page, int size) {
    if (page < 0) {
      throw new ValidationException("Page index must be greater than or equal to 0");
    }
    if (size < MIN_PAGE_SIZE || size > MAX_PAGE_SIZE) {
      throw new ValidationException("Page size must be between 1 and 100");
    }
  }

  private DateWindow resolveWindow(ReportQuery query, LocalDate today) {
    DateWindow preset = presetWindow(query.dateRange(), today);
    LocalDate from = parseDate(query.from(), "from");
    LocalDate to = parseDate(query.to(), "to");
    if (from == null && to == null) {
      return preset;
    }
    LocalDate end = to == null ? today : to;
    LocalDate start = from == null ? end.minusDays(DEFAULT_WINDOW_DAYS - 1L) : from;
    if (start.isAfter(end)) {
      throw new ValidationException("Parameter 'from' must be on or before 'to'");
    }
    if (ChronoUnit.DAYS.between(start, end) >= MAX_WINDOW_DAYS) {
      throw new ValidationException("Date window must not exceed 366 days");
    }
    return new DateWindow(start, end);
  }

  private static DateWindow presetWindow(String dateRange, LocalDate today) {
    String normalized = normalize(dateRange);
    String preset = normalized == null ? PRESET_7D : normalized.toLowerCase(Locale.ROOT);
    return switch (preset) {
      case PRESET_TODAY -> new DateWindow(today, today);
      case PRESET_7D -> new DateWindow(today.minusDays(DEFAULT_WINDOW_DAYS - 1L), today);
      case PRESET_30D -> new DateWindow(today.minusDays(29), today);
      default -> throw new ValidationException("Invalid dateRange: expected today, 7d, or 30d");
    };
  }

  private static LocalDate parseDate(String value, String name) {
    String normalized = normalize(value);
    if (normalized == null) {
      return null;
    }
    try {
      return LocalDate.parse(normalized);
    } catch (DateTimeParseException ex) {
      throw new ValidationException("Invalid '" + name + "' date: expected yyyy-MM-dd");
    }
  }

  private static AuditEventType parseEventType(String value) {
    String normalized = normalize(value);
    if (normalized == null) {
      return null;
    }
    try {
      return AuditEventType.valueOf(normalized.toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException ex) {
      throw new ValidationException("Invalid eventType: " + normalized);
    }
  }

  private static boolean isInWindow(AuditEvent event, DateWindow window, ZoneId zone) {
    LocalDate day = event.timestamp().atZone(zone).toLocalDate();
    return !day.isBefore(window.from()) && !day.isAfter(window.to());
  }

  private static boolean isVisibleTo(
      AuditEvent event, List<String> heldClients, String actorDisplayName) {
    return switch (event.eventType()) {
      case CHECK, CREATE, EDIT -> isHeldClient(event.clientId(), heldClients);
      case SIGN_IN, SIGN_OUT -> actorDisplayName != null && actorDisplayName.equals(event.actor());
    };
  }

  private static boolean isHeldClient(String client, List<String> heldClients) {
    return client != null
        && heldClients.stream().anyMatch(held -> held != null && held.equalsIgnoreCase(client));
  }

  private long countActiveEntitlements(
      List<String> heldClients, String clientFilter, String accountFilter) {
    return entitlementRepository.findAll().stream()
        .filter(entitlement -> isHeldClient(entitlement.client(), heldClients))
        .filter(
            entitlement ->
                clientFilter == null || clientFilter.equalsIgnoreCase(entitlement.client()))
        .filter(
            entitlement ->
                accountFilter == null || accountFilter.equals(entitlement.accountNumber()))
        .count();
  }

  private List<DailyCheck> buildDailyChecks(
      List<AuditEvent> checks, DateWindow window, ZoneId zone) {
    Map<LocalDate, List<AuditEvent>> byDay =
        checks.stream()
            .collect(Collectors.groupingBy(event -> event.timestamp().atZone(zone).toLocalDate()));
    List<DailyCheck> buckets = new ArrayList<>();
    for (LocalDate day = window.from(); !day.isAfter(window.to()); day = day.plusDays(1)) {
      List<AuditEvent> dayChecks = byDay.getOrDefault(day, List.of());
      buckets.add(
          new DailyCheck(
              day,
              dayChecks.stream().filter(GetReportsUseCase::isAllowedResult).count(),
              dayChecks.stream().filter(GetReportsUseCase::isDeniedResult).count()));
    }
    return buckets;
  }

  private static List<AuditLogItem> pageOf(List<AuditEvent> events, int page, int size) {
    long fromIndex = (long) page * size;
    if (fromIndex >= events.size()) {
      return List.of();
    }
    int start = (int) fromIndex;
    int end = Math.min(start + size, events.size());
    return events.subList(start, end).stream().map(AuditLogItem::from).toList();
  }

  private static BigDecimal rate(long part, long total) {
    if (total == 0) {
      return BigDecimal.ZERO.setScale(1);
    }
    return BigDecimal.valueOf(part)
        .multiply(HUNDRED)
        .divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
  }

  private static boolean isAllowedResult(AuditEvent event) {
    return "Allowed".equalsIgnoreCase(event.result());
  }

  private static boolean isDeniedResult(AuditEvent event) {
    return "Denied".equalsIgnoreCase(event.result());
  }

  private static String normalize(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    return value.trim();
  }

  private record DateWindow(LocalDate from, LocalDate to) {}
}
