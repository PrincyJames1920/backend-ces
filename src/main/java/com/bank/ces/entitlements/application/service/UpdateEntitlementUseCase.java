package com.bank.ces.entitlements.application.service;

import com.bank.ces.entitlements.application.dto.EntitlementResponse;
import com.bank.ces.entitlements.application.dto.UpdateEntitlementRequest;
import com.bank.ces.entitlements.application.validator.EntitlementValidator;
import com.bank.ces.entitlements.domain.exception.ForbiddenClientException;
import com.bank.ces.entitlements.domain.exception.NotFoundException;
import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.domain.repository.EntitlementRepository;
import java.util.List;

/**
 * Use case for updating an existing entitlement with validation, authorization, and synchronous
 * audit logging.
 *
 * <p>Implements AC-049..051 (natural key immutability, successful update, synchronous audit
 * logging).
 */
public class UpdateEntitlementUseCase {

  private final EntitlementRepository entitlementRepository;
  private final EntitlementValidator entitlementValidator;
  private final AuditService auditService;

  /**
   * Constructs the use case with required dependencies.
   *
   * @param entitlementRepository entitlement repository for persistence
   * @param entitlementValidator domain validator for business rules
   * @param auditService audit service for logging events
   */
  public UpdateEntitlementUseCase(
      EntitlementRepository entitlementRepository,
      EntitlementValidator entitlementValidator,
      AuditService auditService) {
    this.entitlementRepository = entitlementRepository;
    this.entitlementValidator = entitlementValidator;
    this.auditService = auditService;
  }

  /**
   * Executes the update entitlement use case.
   *
   * @param id composite slug identifier ({accountNumber}-{paymentType})
   * @param request the update request with mutable fields
   * @param heldClients client organizations accessible to the authenticated caller
   * @param correlationId request correlation UUID for audit tracing
   * @param actor user display name for audit logging
   * @return the updated entitlement as a response DTO
   * @throws NotFoundException if entitlement with given id does not exist
   * @throws ForbiddenClientException if user lacks authorization for the entitlement's client
   * @throws com.bank.ces.entitlements.domain.exception.ValidationException if validation fails
   *     (AC-049, AC-044, AC-045)
   */
  public EntitlementResponse execute(
      String id,
      UpdateEntitlementRequest request,
      List<String> heldClients,
      String correlationId,
      String actor) {
    // Fetch existing entitlement or throw 404
    Entitlement existing =
        entitlementRepository
            .findById(id)
            .orElseThrow(() -> new NotFoundException("Entitlement not found: " + id));

    // Check authorization scope
    if (!isClientAuthorized(existing.client(), heldClients)) {
      throw new ForbiddenClientException("User is not authorized for client: " + existing.client());
    }

    // AC-049 & AC-044 & AC-045: Validate immutability and mutable fields
    entitlementValidator.validateUpdateRequest(request, existing);

    // AC-050: Merge updates (only mutable fields)
    Entitlement updated =
        new Entitlement(
            existing.id(),
            existing.client(),
            existing.accountNumber(),
            request.channel() != null ? request.channel() : existing.channel(),
            request.productEligibility() != null
                ? request.productEligibility()
                : existing.productEligibility(),
            existing.paymentType(),
            request.perTxnLimit() != null ? request.perTxnLimit() : existing.perTxnLimit(),
            request.dailyLimit() != null ? request.dailyLimit() : existing.dailyLimit(),
            request.deploymentId() != null ? request.deploymentId() : existing.deploymentId());

    entitlementRepository.save(updated);

    // AC-051: Record EDIT audit event synchronously
    auditService.recordEditEntitlement(
        correlationId, actor, existing.client(), existing.accountNumber(), id);

    return EntitlementResponse.from(updated);
  }

  /**
   * Checks if a client is in the user's list of held clients.
   *
   * @param entitlementClient the client associated with the entitlement
   * @param heldClients user's authorized clients
   * @return true if authorized, false otherwise
   */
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
}
