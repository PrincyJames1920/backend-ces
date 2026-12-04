package com.bank.ces.entitlements.application.service;

import com.bank.ces.entitlements.application.dto.CreateEntitlementRequest;
import com.bank.ces.entitlements.application.dto.EntitlementResponse;
import com.bank.ces.entitlements.application.validator.EntitlementValidator;
import com.bank.ces.entitlements.domain.exception.DuplicateEntitlementException;
import com.bank.ces.entitlements.domain.exception.ForbiddenClientException;
import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.domain.model.Usage;
import com.bank.ces.entitlements.domain.repository.EntitlementRepository;
import com.bank.ces.entitlements.domain.repository.UsageRepository;
import java.math.BigDecimal;
import java.util.List;

/**
 * Use case for creating a new entitlement with validation, authorization, and synchronous audit
 * logging.
 *
 * <p>Implements AC-042..048 and AC-051 (synchronous audit logging).
 */
public class CreateEntitlementUseCase {

  private final EntitlementRepository entitlementRepository;
  private final EntitlementValidator entitlementValidator;
  private final AuditService auditService;
  private final UsageRepository usageRepository;

  /**
   * Constructs the use case with required dependencies.
   *
   * @param entitlementRepository entitlement repository for persistence
   * @param entitlementValidator domain validator for business rules
   * @param auditService audit service for logging events
   * @param usageRepository usage repository used to initialize daily usage for new accounts
   */
  public CreateEntitlementUseCase(
      EntitlementRepository entitlementRepository,
      EntitlementValidator entitlementValidator,
      AuditService auditService,
      UsageRepository usageRepository) {
    this.entitlementRepository = entitlementRepository;
    this.entitlementValidator = entitlementValidator;
    this.auditService = auditService;
    this.usageRepository = usageRepository;
  }

  /**
   * Executes the create entitlement use case.
   *
   * @param request the create request with all mandatory fields
   * @param heldClients client organizations accessible to the authenticated caller
   * @param correlationId request correlation UUID for audit tracing
   * @param actor user display name for audit logging
   * @return the created entitlement as a response DTO
   * @throws com.bank.ces.entitlements.domain.exception.ValidationException if validation fails
   *     (AC-042..045)
   * @throws ForbiddenClientException if user lacks authorization for the requested client (AC-047)
   * @throws DuplicateEntitlementException if entitlement with same natural key exists (AC-046)
   */
  public EntitlementResponse execute(
      CreateEntitlementRequest request,
      List<String> heldClients,
      String correlationId,
      String actor) {
    // Validate request against all business rules (AC-042..045)
    entitlementValidator.validateCreateRequest(request);

    // AC-047: Enforce client authorization scope
    if (!isClientAuthorized(request.client(), heldClients)) {
      throw new ForbiddenClientException("User is not authorized for client: " + request.client());
    }

    // AC-046: Check for duplicate natural key (accountNumber, paymentType)
    String compositeId = buildCompositeId(request.accountNumber(), request.paymentType().name());
    if (entitlementRepository.findById(compositeId).isPresent()) {
      throw new DuplicateEntitlementException(
          "Entitlement already exists for account "
              + request.accountNumber()
              + " with payment type "
              + request.paymentType());
    }

    // Initialize zero daily usage before the entitlement so checks never find an entitlement
    // without its usage record. An existing record (e.g. seeded) is never overwritten.
    String accountNumber = request.accountNumber().trim();
    if (usageRepository.findByAccountNumber(accountNumber).isEmpty()) {
      usageRepository.save(new Usage(accountNumber, BigDecimal.ZERO.setScale(2)));
    }

    // AC-048: Create and persist entitlement
    Entitlement entitlement =
        new Entitlement(
            compositeId,
            request.client(),
            request.accountNumber(),
            request.channel(),
            request.productEligibility(),
            request.paymentType(),
            request.perTxnLimit(),
            request.dailyLimit(),
            request.deploymentId());

    entitlementRepository.save(entitlement);

    // AC-051: Record CREATE audit event synchronously
    auditService.recordCreateEntitlement(
        correlationId, actor, request.client(), request.accountNumber(), compositeId);

    return EntitlementResponse.from(entitlement);
  }

  /**
   * Checks if a client is in the user's list of held clients.
   *
   * @param requestedClient the client name from the request
   * @param heldClients user's authorized clients
   * @return true if authorized, false otherwise
   */
  private boolean isClientAuthorized(String requestedClient, List<String> heldClients) {
    if (requestedClient == null
        || requestedClient.isBlank()
        || heldClients == null
        || heldClients.isEmpty()) {
      return false;
    }

    return heldClients.stream()
        .anyMatch(held -> held != null && held.equalsIgnoreCase(requestedClient));
  }

  /**
   * Builds the composite slug id from account number and payment type.
   *
   * @param accountNumber account number
   * @param paymentType payment type name
   * @return composite id in format {accountNumber}-{paymentType}
   */
  private String buildCompositeId(String accountNumber, String paymentType) {
    return accountNumber + "-" + paymentType;
  }
}
