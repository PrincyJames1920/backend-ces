package com.bank.ces.entitlements.application.service;

import com.bank.ces.entitlements.application.dto.CheckEntitlementRequest;
import com.bank.ces.entitlements.application.dto.CheckEntitlementResponse;
import com.bank.ces.entitlements.domain.exception.ValidationException;
import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.domain.model.EntitlementDecision;
import com.bank.ces.entitlements.domain.model.Usage;
import com.bank.ces.entitlements.domain.repository.EntitlementRepository;
import com.bank.ces.entitlements.domain.repository.UsageRepository;
import com.bank.ces.entitlements.domain.service.EntitlementDecisionEngine;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Application orchestration for entitlement checks and synchronous CHECK auditing. */
public class CheckEntitlementUseCase {

  private static final Logger LOGGER = LoggerFactory.getLogger(CheckEntitlementUseCase.class);

  private final EntitlementRepository entitlementRepository;
  private final UsageRepository usageRepository;
  private final EntitlementDecisionEngine decisionEngine;
  private final AuditService auditService;

  /**
   * Constructs a check use case.
   *
   * @param entitlementRepository entitlement lookup repository
   * @param usageRepository static usage lookup repository
   * @param decisionEngine pure domain evaluator
   * @param auditService synchronous audit service
   */
  public CheckEntitlementUseCase(
      EntitlementRepository entitlementRepository,
      UsageRepository usageRepository,
      EntitlementDecisionEngine decisionEngine,
      AuditService auditService) {
    this.entitlementRepository = entitlementRepository;
    this.usageRepository = usageRepository;
    this.decisionEngine = decisionEngine;
    this.auditService = auditService;
  }

  /**
   * Executes an authenticated, client-scoped entitlement check.
   *
   * @param request check input
   * @param heldClients caller client scope
   * @param correlationId request correlation UUID
   * @param actor display name
   * @param operatorUsername username
   * @return completed decision response
   */
  public CheckEntitlementResponse execute(
      CheckEntitlementRequest request,
      List<String> heldClients,
      String correlationId,
      String actor,
      String operatorUsername) {
    validateRequest(request);

    String paymentType = request.paymentType().name();
    String entitlementId = request.accountNumber().trim() + "-" + paymentType;
    Entitlement entitlement = null;
    EntitlementDecision decision = null;
    try {
      entitlement = entitlementRepository.findById(entitlementId).orElse(null);
    } catch (RuntimeException exception) {
      LOGGER.error(
          "Entitlement lookup failed for account {} (correlation {})",
          request.accountNumber(),
          correlationId,
          exception);
      decision = systemError();
    }

    if (entitlement != null && !isClientAuthorized(entitlement.client(), heldClients)) {
      entitlement = null;
    }

    Usage usage = null;
    if (decision == null && entitlement != null) {
      try {
        usage = usageRepository.findByAccountNumber(request.accountNumber().trim()).orElse(null);
      } catch (RuntimeException exception) {
        LOGGER.error(
            "Static usage lookup failed for account {} (correlation {})",
            request.accountNumber(),
            correlationId,
            exception);
      }
    }

    if (decision == null) {
      try {
        decision =
            decisionEngine.evaluate(
                request.accountNumber().trim(),
                request.channel().trim(),
                request.paymentType(),
                request.amount(),
                entitlement,
                usage);
      } catch (RuntimeException exception) {
        LOGGER.error(
            "Entitlement evaluation failed for account {} (correlation {})",
            request.accountNumber(),
            correlationId,
            exception);
        decision = systemError();
      }
    }

    auditService.recordCheck(
        correlationId,
        actor,
        operatorUsername,
        entitlement == null ? null : entitlement.client(),
        request.accountNumber().trim(),
        request.channel().trim(),
        paymentType,
        request.amount(),
        decision.allowed(),
        decision.reasonCode(),
        decision.message(),
        usage == null ? null : usage.usedToday());

    return new CheckEntitlementResponse(
        decision.allowed(), decision.reasonCode(), decision.message());
  }

  private void validateRequest(CheckEntitlementRequest request) {
    if (request == null) {
      throw new ValidationException("Check request is required");
    }
    if (request.accountNumber() == null || request.accountNumber().isBlank()) {
      throw new ValidationException("accountNumber is required");
    }
    if (!request.accountNumber().trim().matches("\\d+")) {
      throw new ValidationException("accountNumber must contain only digits");
    }
    if (request.channel() == null || request.channel().isBlank()) {
      throw new ValidationException("channel is required");
    }
    if (request.paymentType() == null) {
      throw new ValidationException("paymentType is required");
    }
    if (request.amount() == null) {
      throw new ValidationException("Amount is required");
    }
    if (request.amount().signum() <= 0) {
      throw new ValidationException("Amount must be positive");
    }
    if (request.amount().scale() > 2) {
      throw new ValidationException("Amount must have at most 2 decimal places");
    }
  }

  private boolean isClientAuthorized(String entitlementClient, List<String> heldClients) {
    if (entitlementClient == null
        || entitlementClient.isBlank()
        || heldClients == null
        || heldClients.isEmpty()) {
      return false;
    }
    return heldClients.stream()
        .anyMatch(held -> held != null && held.equalsIgnoreCase(entitlementClient));
  }

  private EntitlementDecision systemError() {
    return new EntitlementDecision(
        false, "SYSTEM_ERROR", "System error / missing entitlement data");
  }
}
