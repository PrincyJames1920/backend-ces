package com.bank.ces.entitlements.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bank.ces.entitlements.application.dto.ReportQuery;
import com.bank.ces.entitlements.application.dto.ReportResponse;
import com.bank.ces.entitlements.application.dto.ReportResponse.AuditLogItem;
import com.bank.ces.entitlements.application.dto.ReportResponse.DailyCheck;
import com.bank.ces.entitlements.domain.exception.ValidationException;
import com.bank.ces.entitlements.domain.model.AuditEvent;
import com.bank.ces.entitlements.domain.model.AuditEventType;
import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.domain.model.PaymentType;
import com.bank.ces.entitlements.persistence.memory.InMemoryAuditRepository;
import com.bank.ces.entitlements.persistence.memory.InMemoryEntitlementRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GetReportsUseCaseTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-12-02T20:00:00Z"), ZoneOffset.UTC);
  private static final List<String> HOLDS_ALL = List.of("Qualia", "SoftPro");
  private static final List<String> HOLDS_QUALIA = List.of("Qualia");
  private static final String BANK_USER = "Bank User";
  private static final String ADMIN = "Admin";

  private InMemoryAuditRepository auditRepository;
  private GetReportsUseCase useCase;

  @BeforeEach
  void setUp() {
    auditRepository = new InMemoryAuditRepository();
    InMemoryEntitlementRepository entitlementRepository = new InMemoryEntitlementRepository();
    entitlementRepository.save(entitlement("1234", "Qualia", "Qualia Shield"));
    entitlementRepository.save(entitlement("4567", "Qualia", "Qualia Shield"));
    entitlementRepository.save(entitlement("8901", "SoftPro", "SoftPro"));
    useCase = new GetReportsUseCase(auditRepository, entitlementRepository, CLOCK);

    check("2026-12-02T14:02:00Z", BANK_USER, "Allowed", "Qualia", "1234");
    check("2026-12-02T11:15:00Z", BANK_USER, "Denied", "Qualia", "4567");
    check("2026-12-01T10:00:00Z", "SoftPro", "Denied", "SoftPro", "8901");
    change("2026-12-01T13:47:00Z", AuditEventType.EDIT, BANK_USER, "Qualia", "4567");
    auth("2026-11-30T09:30:00Z", BANK_USER, AuditEventType.SIGN_IN, "SSO");
    auth("2026-11-30T17:00:00Z", ADMIN, AuditEventType.SIGN_IN, "ADMIN");
    auth("2026-11-29T16:00:00Z", ADMIN, AuditEventType.SIGN_OUT, null);
    auth("2026-11-29T08:00:00Z", BANK_USER, AuditEventType.SIGN_OUT, null);
    change("2026-11-28T10:00:00Z", AuditEventType.CREATE, BANK_USER, "Qualia", "1234");
    check("2026-11-20T10:00:00Z", BANK_USER, "Allowed", "Qualia", "1234");
  }

  @Test
  @DisplayName("US-009 AC-086: Qualia-only session sees no SoftPro records in any section")
  void shouldExcludeSoftProRecordsFromEverySectionWhenHoldingQualiaOnly() {
    ReportResponse report =
        execute(query("30d", null, null, null, null, null), HOLDS_QUALIA, "Scoped User");

    assertThat(report.metrics().totalChecks()).isEqualTo(3);
    assertThat(report.metrics().allowed()).isEqualTo(2);
    assertThat(report.metrics().denied()).isEqualTo(1);
    assertThat(report.metrics().activeEntitlements()).isEqualTo(2);
    assertThat(report.dailyChecks().stream().mapToLong(DailyCheck::deniedCount).sum()).isEqualTo(1);
    assertThat(report.auditLog()).hasSize(5);
    assertThat(report.auditLogTotalElements()).isEqualTo(5);
    assertThat(report.auditLog())
        .allSatisfy(item -> assertThat(item.clientId()).isEqualTo("Qualia"));
  }

  @Test
  @DisplayName("US-009 AC-087: Sign-in and sign-out rows are limited to the caller's own user")
  void shouldShowOnlyCallerSignInAndSignOutRows() {
    List<AuditLogItem> adminAuth =
        authRows(execute(query(null, null, null, null, null, null), HOLDS_ALL, ADMIN));
    List<AuditLogItem> bankUserAuth =
        authRows(execute(query(null, null, null, null, null, null), HOLDS_ALL, BANK_USER));

    assertThat(adminAuth).hasSize(2).extracting(AuditLogItem::user).containsOnly(ADMIN);
    assertThat(adminAuth)
        .extracting(AuditLogItem::action)
        .containsExactlyInAnyOrder("Sign in (Admin)", "Sign out");
    assertThat(bankUserAuth).hasSize(2).extracting(AuditLogItem::user).containsOnly(BANK_USER);
  }

  @Test
  @DisplayName("US-009 AC-088: Inclusive from and to boundaries admit 00:00 and 23:59:59 only")
  void shouldIncludeInclusiveBoundaryDaysAndExcludeNeighbors() {
    check("2026-11-25T23:59:59Z", BANK_USER, "Allowed", "Qualia", "1234");
    check("2026-11-26T00:00:00Z", BANK_USER, "Denied", "Qualia", "1234");
    check("2026-12-02T23:59:59Z", BANK_USER, "Allowed", "Qualia", "1234");
    check("2026-12-03T00:00:00Z", BANK_USER, "Allowed", "Qualia", "1234");

    ReportResponse report =
        execute(query(null, "2026-11-26", "2026-12-02", null, null, null), HOLDS_ALL, BANK_USER);

    assertThat(report.metrics().totalChecks()).isEqualTo(5);
    assertThat(report.metrics().allowed()).isEqualTo(2);
    assertThat(report.metrics().denied()).isEqualTo(3);
    assertThat(report.dailyChecks()).hasSize(7);
    assertThat(report.dailyChecks().get(0))
        .isEqualTo(new DailyCheck(LocalDate.of(2026, 11, 26), 0, 1));
  }

  @Test
  @DisplayName("US-009 AC-088: Presets today, 7d (default), and 30d select the documented windows")
  void shouldApplyTodayAndSevenAndThirtyDayPresetWindows() {
    ReportResponse today =
        execute(query("today", null, null, null, null, null), HOLDS_ALL, BANK_USER);
    ReportResponse defaultWindow =
        execute(query(null, null, null, null, null, null), HOLDS_ALL, BANK_USER);
    ReportResponse thirtyDays =
        execute(query("30d", null, null, null, null, null), HOLDS_ALL, BANK_USER);

    assertThat(today.metrics().totalChecks()).isEqualTo(2);
    assertThat(today.dailyChecks()).hasSize(1);
    assertThat(defaultWindow.metrics().totalChecks()).isEqualTo(3);
    assertThat(defaultWindow.dailyChecks()).hasSize(7);
    assertThat(thirtyDays.metrics().totalChecks()).isEqualTo(4);
    assertThat(thirtyDays.dailyChecks()).hasSize(30);
  }

  @Test
  @DisplayName("US-009 AC-089: Client, account, and eventType filters combine conjunctively")
  void shouldApplyClientAccountAndEventTypeConjunctively() {
    ReportResponse report =
        execute(query("30d", null, null, "Qualia", "1234", "CHECK"), HOLDS_ALL, BANK_USER);

    assertThat(report.auditLog()).hasSize(2);
    assertThat(report.auditLog())
        .allSatisfy(
            item -> {
              assertThat(item.clientId()).isEqualTo("Qualia");
              assertThat(item.accountNumber()).isEqualTo("1234");
              assertThat(item.eventType()).isEqualTo("CHECK");
            });
  }

  @Test
  @DisplayName("US-009 AC-089: Client or account filter excludes sign-in and sign-out rows")
  void shouldExcludeSignInRowsWhenClientOrAccountFilterApplied() {
    ReportResponse report =
        execute(query(null, null, null, "Qualia", null, null), HOLDS_ALL, BANK_USER);

    assertThat(report.auditLog()).noneMatch(item -> item.eventType().startsWith("SIGN_"));
    assertThat(report.metrics().totalChecks()).isEqualTo(2);
  }

  @Test
  @DisplayName(
      "US-009 AC-090: Metrics compute counts, rates, limit changes, and active entitlements")
  void shouldComputeMetricsFromFilteredRows() {
    ReportResponse all = execute(query(null, null, null, null, null, null), HOLDS_ALL, BANK_USER);
    ReportResponse scoped =
        execute(query(null, null, null, "Qualia", "4567", null), HOLDS_ALL, BANK_USER);
    ReportResponse signInsOnly =
        execute(query(null, null, null, null, null, "SIGN_IN"), HOLDS_ALL, BANK_USER);

    assertThat(all.metrics().totalChecks()).isEqualTo(3);
    assertThat(all.metrics().allowed()).isEqualTo(1);
    assertThat(all.metrics().denied()).isEqualTo(2);
    assertThat(all.metrics().allowedRate()).isEqualTo(new BigDecimal("33.3"));
    assertThat(all.metrics().deniedRate()).isEqualTo(new BigDecimal("66.7"));
    assertThat(all.metrics().limitChanges()).isEqualTo(2);
    assertThat(all.metrics().activeEntitlements()).isEqualTo(3);

    assertThat(scoped.metrics().totalChecks()).isEqualTo(1);
    assertThat(scoped.metrics().deniedRate()).isEqualTo(new BigDecimal("100.0"));
    assertThat(scoped.metrics().allowedRate()).isEqualTo(new BigDecimal("0.0"));
    assertThat(scoped.metrics().limitChanges()).isEqualTo(1);
    assertThat(scoped.metrics().activeEntitlements()).isEqualTo(1);

    assertThat(signInsOnly.metrics().totalChecks()).isZero();
    assertThat(signInsOnly.metrics().allowedRate().toPlainString()).isEqualTo("0.0");
    assertThat(signInsOnly.metrics().deniedRate().toPlainString()).isEqualTo("0.0");
  }

  @Test
  @DisplayName("US-009 AC-091: Daily buckets carry date, allowedCount, and deniedCount per day")
  void shouldBucketChecksPerCalendarDayWithZeroFill() {
    ReportResponse report =
        execute(query(null, null, null, null, null, null), HOLDS_ALL, BANK_USER);

    assertThat(report.dailyChecks()).hasSize(7);
    assertThat(report.dailyChecks())
        .contains(
            new DailyCheck(LocalDate.of(2026, 11, 26), 0, 0),
            new DailyCheck(LocalDate.of(2026, 12, 1), 0, 1),
            new DailyCheck(LocalDate.of(2026, 12, 2), 1, 1));
    assertThat(report.dailyChecks().stream().mapToLong(DailyCheck::allowedCount).sum())
        .isEqualTo(report.metrics().allowed());
    assertThat(report.dailyChecks().stream().mapToLong(DailyCheck::deniedCount).sum())
        .isEqualTo(report.metrics().denied());
  }

  @Test
  @DisplayName("US-009 AC-083: Audit log is newest-first, paged, with derived action strings")
  void shouldPageNewestFirstWithDerivedActions() {
    ReportResponse full = execute(query(null, null, null, null, null, null), HOLDS_ALL, BANK_USER);
    ReportResponse secondPage =
        execute(new ReportQuery(null, null, null, null, null, null, 1, 2), HOLDS_ALL, BANK_USER);

    assertThat(full.auditLog())
        .extracting(AuditLogItem::action)
        .containsExactly(
            "Check 1234",
            "Check 4567",
            "Edit 4567",
            "Check 8901",
            "Sign in (SSO)",
            "Sign out",
            "Create 1234");
    assertThat(full.auditLogTotalElements()).isEqualTo(7);
    assertThat(secondPage.auditLog())
        .extracting(AuditLogItem::action)
        .containsExactly("Edit 4567", "Check 8901");
    assertThat(secondPage.auditLogTotalElements()).isEqualTo(7);
  }

  @Test
  @DisplayName("US-009 AC-088: Rejects a malformed from date with a validation error")
  void shouldRejectMalformedFromDate() {
    assertThatThrownBy(
            () -> execute(query(null, "2026-13-01", null, null, null, null), HOLDS_ALL, BANK_USER))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("Invalid 'from' date");
  }

  @Test
  @DisplayName("US-009 AC-088: Rejects a from date after the to date")
  void shouldRejectFromAfterTo() {
    assertThatThrownBy(
            () ->
                execute(
                    query(null, "2026-12-02", "2026-12-01", null, null, null),
                    HOLDS_ALL,
                    BANK_USER))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("on or before");
  }

  @Test
  @DisplayName("US-009 AC-088: Rejects an unknown date range preset")
  void shouldRejectUnknownDateRangePreset() {
    assertThatThrownBy(
            () -> execute(query("90d", null, null, null, null, null), HOLDS_ALL, BANK_USER))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("Invalid dateRange");
  }

  @Test
  @DisplayName("US-009 AC-089: Rejects an unknown event type filter")
  void shouldRejectUnknownEventType() {
    assertThatThrownBy(
            () -> execute(query(null, null, null, null, null, "BOGUS"), HOLDS_ALL, BANK_USER))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("Invalid eventType");
  }

  @Test
  @DisplayName("US-009 AC-083: Rejects out-of-range page index and page size")
  void shouldRejectInvalidPagingParameters() {
    assertThatThrownBy(
            () ->
                execute(
                    new ReportQuery(null, null, null, null, null, null, -1, 20),
                    HOLDS_ALL,
                    BANK_USER))
        .isInstanceOf(ValidationException.class);
    assertThatThrownBy(
            () ->
                execute(
                    new ReportQuery(null, null, null, null, null, null, 0, 0),
                    HOLDS_ALL,
                    BANK_USER))
        .isInstanceOf(ValidationException.class);
    assertThatThrownBy(
            () ->
                execute(
                    new ReportQuery(null, null, null, null, null, null, 0, 101),
                    HOLDS_ALL,
                    BANK_USER))
        .isInstanceOf(ValidationException.class);
  }

  @Test
  @DisplayName("US-009 AC-088: A to-only query defaults to the seven days ending on to")
  void shouldDefaultToSevenDaysEndingOnToWhenOnlyToSupplied() {
    ReportResponse report =
        execute(query(null, null, "2026-12-02", null, null, null), HOLDS_ALL, BANK_USER);

    assertThat(report.dailyChecks()).hasSize(7);
    assertThat(report.dailyChecks().get(0).date()).isEqualTo(LocalDate.parse("2026-11-26"));
    assertThat(report.dailyChecks().get(6).date()).isEqualTo(LocalDate.parse("2026-12-02"));
  }

  @Test
  @DisplayName("US-009 AC-088: A from-only query runs from that date through today")
  void shouldRunFromDateThroughTodayWhenOnlyFromSupplied() {
    ReportResponse report =
        execute(query(null, "2026-11-26", null, null, null, null), HOLDS_ALL, BANK_USER);

    assertThat(report.dailyChecks()).hasSize(7);
    assertThat(report.dailyChecks().get(0).date()).isEqualTo(LocalDate.parse("2026-11-26"));
    assertThat(report.dailyChecks().get(6).date()).isEqualTo(LocalDate.parse("2026-12-02"));
  }

  @Test
  @DisplayName("US-009 AC-088: An invalid dateRange is rejected even when explicit dates are given")
  void shouldRejectInvalidDateRangeWhenExplicitDatesGiven() {
    assertThatThrownBy(
            () ->
                execute(
                    query("bogus", "2026-11-26", "2026-12-02", null, null, null),
                    HOLDS_ALL,
                    BANK_USER))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("Invalid dateRange");
  }

  @Test
  @DisplayName("US-009 AC-088: Rejects a date window longer than 366 days")
  void shouldRejectWindowLongerThan366Days() {
    assertThatThrownBy(
            () ->
                execute(
                    query(null, "2025-12-01", "2026-12-02", null, null, null),
                    HOLDS_ALL,
                    BANK_USER))
        .isInstanceOf(ValidationException.class)
        .hasMessageContaining("must not exceed 366 days");
  }

  @Test
  @DisplayName("US-009 AC-083: A page past the last page returns no rows with the full total")
  void shouldReturnEmptyAuditLogPastLastPageWithFullTotal() {
    ReportResponse report =
        execute(new ReportQuery(null, null, null, null, null, null, 10, 2), HOLDS_ALL, BANK_USER);

    assertThat(report.auditLog()).isEmpty();
    assertThat(report.auditLogTotalElements()).isEqualTo(7);
  }

  private ReportResponse execute(ReportQuery query, List<String> heldClients, String displayName) {
    return useCase.execute(query, heldClients, displayName);
  }

  private static List<AuditLogItem> authRows(ReportResponse report) {
    return report.auditLog().stream().filter(item -> item.eventType().startsWith("SIGN_")).toList();
  }

  private static ReportQuery query(
      String dateRange, String from, String to, String client, String account, String eventType) {
    return new ReportQuery(dateRange, from, to, client, account, eventType, 0, 20);
  }

  private static Entitlement entitlement(String account, String client, String channel) {
    return new Entitlement(
        account + "-RTP",
        client,
        account,
        channel,
        List.of("RTP-Send"),
        PaymentType.RTP,
        new BigDecimal("25000.00"),
        new BigDecimal("250000.00"),
        null);
  }

  private void check(String timestamp, String actor, String result, String client, String account) {
    save(timestamp, actor, AuditEventType.CHECK, null, result, client, account);
  }

  private void change(
      String timestamp, AuditEventType type, String actor, String client, String account) {
    save(timestamp, actor, type, null, "Saved", client, account);
  }

  private void auth(String timestamp, String actor, AuditEventType type, String method) {
    save(timestamp, actor, type, method, "Success", null, null);
  }

  private void save(
      String timestamp,
      String actor,
      AuditEventType type,
      String method,
      String result,
      String client,
      String account) {
    auditRepository.save(
        new AuditEvent(
            UUID.randomUUID().toString(),
            "corr-test",
            Instant.parse(timestamp),
            actor,
            type,
            method,
            result,
            client,
            account,
            Map.of()));
  }
}
