package com.bank.ces.entitlements.application.service;

import com.bank.ces.entitlements.domain.model.AuditEvent;
import com.bank.ces.entitlements.domain.model.AuditEventType;
import com.bank.ces.entitlements.domain.repository.AuditRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.Map;
import java.util.UUID;

/** Application service responsible for creating and persisting immutable audit events. */
public class AuditService {

  private final AuditRepository auditRepository;
  private final Clock clock;

  /**
   * Constructs an AuditService.
   *
   * @param auditRepository append-only audit repository
   * @param clock injected time provider
   */
  public AuditService(AuditRepository auditRepository, Clock clock) {
    this.auditRepository = auditRepository;
    this.clock = clock;
  }

  /**
   * Records a successful sign-in audit event.
   *
   * @param correlationId request correlation UUID
   * @param actor user display name
   * @param method authentication method ("SSO" or "ADMIN")
   * @return recorded audit event
   */
  public AuditEvent recordSignInSuccess(String correlationId, String actor, String method) {
    AuditEvent event =
        new AuditEvent(
            UUID.randomUUID().toString(),
            correlationId,
            clock.instant(),
            actor,
            AuditEventType.SIGN_IN,
            method,
            "Success",
            null,
            null,
            Map.of());
    return auditRepository.save(event);
  }

  /**
   * Records a failed sign-in audit event.
   *
   * @param correlationId request correlation UUID
   * @param submittedUsername submitted username actor
   * @param method authentication method ("ADMIN")
   * @return recorded audit event
   */
  public AuditEvent recordSignInFailure(
      String correlationId, String submittedUsername, String method) {
    String actor =
        submittedUsername == null || submittedUsername.isBlank() ? "unknown" : submittedUsername;
    AuditEvent event =
        new AuditEvent(
            UUID.randomUUID().toString(),
            correlationId,
            clock.instant(),
            actor,
            AuditEventType.SIGN_IN,
            method,
            "Failed",
            null,
            null,
            Map.of("reason", "Invalid username or password"));
    return auditRepository.save(event);
  }

  /**
   * Records a successful sign-out audit event.
   *
   * @param correlationId request correlation UUID
   * @param actor user display name
   * @return recorded audit event
   */
  public AuditEvent recordSignOut(String correlationId, String actor) {
    AuditEvent event =
        new AuditEvent(
            UUID.randomUUID().toString(),
            correlationId,
            clock.instant(),
            actor,
            AuditEventType.SIGN_OUT,
            null,
            "Success",
            null,
            null,
            Map.of());
    return auditRepository.save(event);
  }

  /**
   * Records a successful entitlement creation audit event.
   *
   * @param correlationId request correlation UUID
   * @param actor user display name
   * @param clientId client name
   * @param accountNumber account number
   * @param entitlementId composite entitlement identifier
   * @return recorded audit event
   */
  public AuditEvent recordCreateEntitlement(
      String correlationId,
      String actor,
      String clientId,
      String accountNumber,
      String entitlementId) {
    AuditEvent event =
        new AuditEvent(
            UUID.randomUUID().toString(),
            correlationId,
            clock.instant(),
            actor,
            AuditEventType.CREATE,
            null,
            "Saved",
            clientId,
            accountNumber,
            Map.of("entitlementId", entitlementId));
    return auditRepository.save(event);
  }

  /**
   * Records a successful entitlement edit audit event.
   *
   * @param correlationId request correlation UUID
   * @param actor user display name
   * @param clientId client name
   * @param accountNumber account number
   * @param entitlementId composite entitlement identifier
   * @return recorded audit event
   */
  public AuditEvent recordEditEntitlement(
      String correlationId,
      String actor,
      String clientId,
      String accountNumber,
      String entitlementId) {
    AuditEvent event =
        new AuditEvent(
            UUID.randomUUID().toString(),
            correlationId,
            clock.instant(),
            actor,
            AuditEventType.EDIT,
            null,
            "Saved",
            clientId,
            accountNumber,
            Map.of("entitlementId", entitlementId));
    return auditRepository.save(event);
  }

  /**
   * Records a completed entitlement check synchronously.
   *
   * @param correlationId request correlation UUID
   * @param actor user display name
   * @param operatorUsername submitted username from the session
   * @param clientId associated client identifier
   * @param accountNumber account number
   * @param channel originating channel
   * @param paymentType payment rail
   * @param amount requested amount
   * @param decision allowed or denied
   * @param reasonCode stable reason code
   * @param reason display reason
   * @param usedToday static usage snapshot
   * @return recorded audit event
   */
  public AuditEvent recordCheck(
      String correlationId,
      String actor,
      String operatorUsername,
      String clientId,
      String accountNumber,
      String channel,
      String paymentType,
      BigDecimal amount,
      boolean decision,
      String reasonCode,
      String reason,
      BigDecimal usedToday) {
    AuditEvent event =
        new AuditEvent(
            UUID.randomUUID().toString(),
            correlationId,
            clock.instant(),
            actor,
            AuditEventType.CHECK,
            null,
            decision ? "Allowed" : "Denied",
            clientId,
            accountNumber,
            Map.of(
                "operatorUsername",
                operatorUsername == null || operatorUsername.isBlank()
                    ? "unknown"
                    : operatorUsername,
                "channel",
                channel == null ? "" : channel,
                "paymentType",
                paymentType,
                "amount",
                amount.setScale(2, java.math.RoundingMode.UNNECESSARY).toPlainString(),
                "decision",
                decision ? "ALLOWED" : "DENIED",
                "reasonCode",
                reasonCode,
                "reason",
                reason,
                "usedToday",
                usedToday == null
                    ? ""
                    : usedToday.scale() > 2
                        ? usedToday.toPlainString()
                        : usedToday
                            .setScale(2, java.math.RoundingMode.UNNECESSARY)
                            .toPlainString()));
    return auditRepository.save(event);
  }
}
