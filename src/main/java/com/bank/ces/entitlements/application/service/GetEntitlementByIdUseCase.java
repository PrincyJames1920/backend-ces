package com.bank.ces.entitlements.application.service;

import com.bank.ces.entitlements.application.dto.EntitlementResponse;
import com.bank.ces.entitlements.domain.exception.NotFoundException;
import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.domain.repository.EntitlementRepository;
import java.util.List;

/**
 * Use case for retrieving a single entitlement by composite slug ({accountNumber}-{paymentType})
 * while enforcing multi-tenant client scope.
 */
public class GetEntitlementByIdUseCase {

  private final EntitlementRepository entitlementRepository;

  /**
   * Constructs the use case with the required entitlement repository.
   *
   * @param entitlementRepository entitlement repository
   */
  public GetEntitlementByIdUseCase(EntitlementRepository entitlementRepository) {
    this.entitlementRepository = entitlementRepository;
  }

  /**
   * Retrieves an entitlement by slug if it exists and belongs to a client held by the caller.
   *
   * @param id composite slug ({accountNumber}-{paymentType})
   * @param heldClients client organizations accessible to the authenticated caller
   * @return entitlement response DTO
   */
  public EntitlementResponse execute(String id, List<String> heldClients) {
    if (id == null || id.isBlank() || heldClients == null || heldClients.isEmpty()) {
      throw new NotFoundException("Entitlement not found");
    }

    Entitlement entitlement =
        entitlementRepository
            .findById(id.trim())
            .filter(
                found ->
                    heldClients.stream()
                        .anyMatch(held -> held != null && held.equalsIgnoreCase(found.client())))
            .orElseThrow(() -> new NotFoundException("Entitlement not found: " + id));

    return EntitlementResponse.from(entitlement);
  }
}
