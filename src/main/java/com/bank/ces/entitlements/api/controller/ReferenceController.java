package com.bank.ces.entitlements.api.controller;

import com.bank.ces.entitlements.application.dto.ClientResponse;
import com.bank.ces.entitlements.application.dto.DeploymentResponse;
import com.bank.ces.entitlements.application.service.GetReferenceDataUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** REST controller for reference catalog endpoints (clients with channels, and deployments). */
@RestController
@RequestMapping("/api/v1/ref")
@Tag(name = "Reference Data", description = "Client, channel, and deployment reference lists")
public class ReferenceController {

  private final GetReferenceDataUseCase getReferenceDataUseCase;

  public ReferenceController(GetReferenceDataUseCase getReferenceDataUseCase) {
    this.getReferenceDataUseCase = getReferenceDataUseCase;
  }

  @GetMapping("/clients")
  @Operation(
      operationId = "getClients",
      summary = "Returns configured client organizations with nested originating channels")
  public ResponseEntity<List<ClientResponse>> getClients() {
    return ResponseEntity.ok(getReferenceDataUseCase.getClients());
  }

  @GetMapping("/deployments")
  @Operation(
      operationId = "getDeployments",
      summary = "Returns recognized infrastructure deployment targets")
  public ResponseEntity<List<DeploymentResponse>> getDeployments() {
    return ResponseEntity.ok(getReferenceDataUseCase.getDeployments());
  }
}
