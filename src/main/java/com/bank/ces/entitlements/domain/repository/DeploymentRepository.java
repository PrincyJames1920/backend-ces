package com.bank.ces.entitlements.domain.repository;

import com.bank.ces.entitlements.domain.model.Deployment;
import java.util.List;
import java.util.Optional;

/** Repository contract for infrastructure deployments. */
public interface DeploymentRepository {

  /**
   * Saves a deployment target.
   *
   * @param deployment deployment to store
   */
  void save(Deployment deployment);

  /**
   * Finds a deployment by identifier.
   *
   * @param deploymentId deployment identifier
   * @return matching deployment if present
   */
  Optional<Deployment> findById(String deploymentId);

  /**
   * Returns all stored deployments.
   *
   * @return list of deployments
   */
  List<Deployment> findAll();
}
