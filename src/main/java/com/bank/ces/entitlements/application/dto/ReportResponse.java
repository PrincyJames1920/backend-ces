package com.bank.ces.entitlements.application.dto;

import com.bank.ces.entitlements.domain.model.AuditEvent;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Composite Audit &amp; Reports response containing summary metrics, daily check buckets, and one
 * page of the audit log.
 *
 * @param metrics summary tiles for the filtered period
 * @param dailyChecks one bucket per calendar day in the filtered period
 * @param auditLog newest-first page of matching audit rows
 * @param auditLogTotalElements number of matching rows across all audit log pages
 */
public record ReportResponse(
    Metrics metrics,
    List<DailyCheck> dailyChecks,
    List<AuditLogItem> auditLog,
    long auditLogTotalElements) {

  /** Creates an immutable ReportResponse with defensive copies of the list sections. */
  public ReportResponse {
    dailyChecks = dailyChecks == null ? List.of() : List.copyOf(dailyChecks);
    auditLog = auditLog == null ? List.of() : List.copyOf(auditLog);
  }

  /**
   * Summary tiles for the filtered period.
   *
   * @param totalChecks number of check events
   * @param allowed number of checks with result Allowed
   * @param denied number of checks with result Denied
   * @param allowedRate allowed share of checks as a percentage (scale 1, HALF_UP; 0.0 if none)
   * @param deniedRate denied share of checks as a percentage (scale 1, HALF_UP; 0.0 if none)
   * @param limitChanges number of Create and Edit events
   * @param activeEntitlements held-client entitlements matching the client and account filters
   */
  public record Metrics(
      long totalChecks,
      long allowed,
      long denied,
      BigDecimal allowedRate,
      BigDecimal deniedRate,
      long limitChanges,
      long activeEntitlements) {}

  /**
   * Check volume for one calendar day.
   *
   * @param date calendar date in the server zone
   * @param allowedCount allowed checks on that date
   * @param deniedCount denied checks on that date
   */
  public record DailyCheck(LocalDate date, long allowedCount, long deniedCount) {}

  /**
   * One audit log row with the display action derived from normalized fields.
   *
   * @param id audit event UUID
   * @param timestamp UTC event timestamp
   * @param user acting user or client system user
   * @param action display action (e.g. "Check 1234", "Sign in (SSO)")
   * @param result outcome string
   * @param clientId associated client, or null
   * @param accountNumber associated account, or null
   * @param eventType audit event type name
   */
  public record AuditLogItem(
      String id,
      Instant timestamp,
      String user,
      String action,
      String result,
      String clientId,
      String accountNumber,
      String eventType) {

    /**
     * Maps a stored audit event to its report row, deriving the action string.
     *
     * @param event stored audit event
     * @return report row
     */
    public static AuditLogItem from(AuditEvent event) {
      return new AuditLogItem(
          event.id(),
          event.timestamp(),
          event.actor(),
          deriveAction(event),
          event.result(),
          event.clientId(),
          event.accountNumber(),
          event.eventType().name());
    }

    private static String deriveAction(AuditEvent event) {
      return switch (event.eventType()) {
        case CHECK -> withAccount("Check", event.accountNumber());
        case EDIT -> withAccount("Edit", event.accountNumber());
        case CREATE -> withAccount("Create", event.accountNumber());
        case SIGN_IN -> signInAction(event.method());
        case SIGN_OUT -> "Sign out";
      };
    }

    private static String signInAction(String method) {
      if ("ADMIN".equals(method)) {
        return "Sign in (Admin)";
      }
      if ("SSO".equals(method)) {
        return "Sign in (SSO)";
      }
      return "Sign in";
    }

    private static String withAccount(String verb, String accountNumber) {
      return accountNumber == null ? verb : verb + " " + accountNumber;
    }
  }
}
