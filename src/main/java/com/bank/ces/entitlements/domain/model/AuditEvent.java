package com.bank.ces.entitlements.domain.model;

import java.time.Instant;
import java.util.Map;

/**
 * Immutable audit record capturing security and operational events.
 *
 * @param id unique event UUID
 * @param correlationId request correlation UUID
 * @param timestamp UTC event timestamp
 * @param actor display name or submitted username of the actor
 * @param eventType event category
 * @param method authentication method ("SSO" or "ADMIN") for sign-in events, or null
 * @param result outcome string (e.g. "Success", "Failed", "Allowed", "Denied", "Saved")
 * @param clientId associated client identifier, or null
 * @param accountNumber associated account number, or null
 * @param details structured context map
 */
public record AuditEvent(
    String id,
    String correlationId,
    Instant timestamp,
    String actor,
    AuditEventType eventType,
    String method,
    String result,
    String clientId,
    String accountNumber,
    Map<String, Object> details) {

  /** Creates an immutable AuditEvent with an unmodifiable details map. */
  public AuditEvent {
    details = details == null ? Map.of() : Map.copyOf(details);
  }
}
