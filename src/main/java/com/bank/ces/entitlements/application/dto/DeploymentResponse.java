package com.bank.ces.entitlements.application.dto;

import com.bank.ces.entitlements.domain.model.Deployment;

/**
 * Reference infrastructure deployment response DTO.
 *
 * @param deploymentId unique deployment code (e.g. "D1234")
 * @param name human-readable deployment name
 */
public record DeploymentResponse(String deploymentId, String name) {

  /**
   * Maps a domain {@link Deployment} to a {@link DeploymentResponse}.
   *
   * @param deployment domain deployment
   * @return mapped response DTO
   */
  public static DeploymentResponse from(Deployment deployment) {
    return new DeploymentResponse(deployment.deploymentId(), deployment.name());
  }
}
