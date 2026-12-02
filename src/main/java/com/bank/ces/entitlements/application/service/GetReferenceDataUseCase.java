package com.bank.ces.entitlements.application.service;

import com.bank.ces.entitlements.application.dto.ClientResponse;
import com.bank.ces.entitlements.application.dto.DeploymentResponse;
import com.bank.ces.entitlements.domain.repository.ClientRepository;
import com.bank.ces.entitlements.domain.repository.DeploymentRepository;
import java.util.Comparator;
import java.util.List;

/** Use case for retrieving reference catalog data (clients with channels, and deployments). */
public class GetReferenceDataUseCase {

  private final ClientRepository clientRepository;
  private final DeploymentRepository deploymentRepository;

  /**
   * Constructs the use case with the required reference repositories.
   *
   * @param clientRepository client repository
   * @param deploymentRepository deployment repository
   */
  public GetReferenceDataUseCase(
      ClientRepository clientRepository, DeploymentRepository deploymentRepository) {
    this.clientRepository = clientRepository;
    this.deploymentRepository = deploymentRepository;
  }

  /**
   * Returns all configured clients with their nested originating channels sorted by name.
   *
   * @return list of client response DTOs
   */
  public List<ClientResponse> getClients() {
    return clientRepository.findAll().stream()
        .map(ClientResponse::from)
        .sorted(Comparator.comparing(ClientResponse::clientName, String.CASE_INSENSITIVE_ORDER))
        .toList();
  }

  /**
   * Returns all configured deployment targets sorted by deployment ID.
   *
   * @return list of deployment response DTOs
   */
  public List<DeploymentResponse> getDeployments() {
    return deploymentRepository.findAll().stream()
        .map(DeploymentResponse::from)
        .sorted(
            Comparator.comparing(DeploymentResponse::deploymentId, String.CASE_INSENSITIVE_ORDER))
        .toList();
  }
}
