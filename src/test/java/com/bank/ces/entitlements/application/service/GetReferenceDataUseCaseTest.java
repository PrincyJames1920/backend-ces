package com.bank.ces.entitlements.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.bank.ces.entitlements.application.dto.ClientResponse;
import com.bank.ces.entitlements.application.dto.DeploymentResponse;
import com.bank.ces.entitlements.domain.model.Client;
import com.bank.ces.entitlements.domain.model.Deployment;
import com.bank.ces.entitlements.persistence.memory.InMemoryClientRepository;
import com.bank.ces.entitlements.persistence.memory.InMemoryDeploymentRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GetReferenceDataUseCaseTest {

  private GetReferenceDataUseCase useCase;

  @BeforeEach
  void setUp() {
    InMemoryClientRepository clientRepository = new InMemoryClientRepository();
    clientRepository.save(new Client("softpro", "SoftPro", List.of("SoftPro")));
    clientRepository.save(new Client("qualia", "Qualia", List.of("Qualia Shield")));

    InMemoryDeploymentRepository deploymentRepository = new InMemoryDeploymentRepository();
    deploymentRepository.save(new Deployment("D5678", "Production Secondary Cluster"));
    deploymentRepository.save(new Deployment("D1234", "Production Primary Cluster"));

    useCase = new GetReferenceDataUseCase(clientRepository, deploymentRepository);
  }

  @Test
  @DisplayName("US-003 AC-031: Returns sorted clients with channels and deployments")
  void shouldReturnSortedClientsAndDeployments() {
    List<ClientResponse> clients = useCase.getClients();
    assertThat(clients).hasSize(2);
    assertThat(clients.get(0).clientName()).isEqualTo("Qualia");
    assertThat(clients.get(0).channels()).containsExactly("Qualia Shield");
    assertThat(clients.get(1).clientName()).isEqualTo("SoftPro");
    assertThat(clients.get(1).channels()).containsExactly("SoftPro");

    List<DeploymentResponse> deployments = useCase.getDeployments();
    assertThat(deployments)
        .extracting(DeploymentResponse::deploymentId)
        .containsExactly("D1234", "D5678");
  }
}
