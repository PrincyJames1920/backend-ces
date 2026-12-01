package com.bank.ces.entitlements.persistence.memory;

import com.bank.ces.entitlements.domain.model.Deployment;
import com.bank.ces.entitlements.domain.repository.DeploymentRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

/** Thread-safe in-memory implementation of {@link DeploymentRepository}. */
@Repository
public class InMemoryDeploymentRepository implements DeploymentRepository {

  private final Map<String, Deployment> deployments = new ConcurrentHashMap<>();

  @Override
  public void save(Deployment deployment) {
    deployments.put(deployment.deploymentId(), deployment);
  }

  @Override
  public Optional<Deployment> findById(String deploymentId) {
    if (deploymentId == null) {
      return Optional.empty();
    }
    return Optional.ofNullable(deployments.get(deploymentId));
  }

  @Override
  public List<Deployment> findAll() {
    return List.copyOf(deployments.values());
  }
}
