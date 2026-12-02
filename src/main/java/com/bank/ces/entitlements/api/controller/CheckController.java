package com.bank.ces.entitlements.api.controller;

import com.bank.ces.entitlements.application.dto.CheckEntitlementRequest;
import com.bank.ces.entitlements.application.dto.CheckEntitlementResponse;
import com.bank.ces.entitlements.application.service.CheckEntitlementUseCase;
import com.bank.ces.entitlements.domain.exception.UnauthorizedException;
import com.bank.ces.entitlements.domain.model.Session;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Authenticated REST endpoint for entitlement decision checks. */
@RestController
@RequestMapping("/api/v1/entitlements")
@Tag(name = "Entitlements", description = "Client-scoped entitlement directory and decision checks")
public class CheckController {

  private static final String AUTH_SESSION_ATTR = "authSession";
  private static final String CORRELATION_ID_KEY = "correlationId";

  private final CheckEntitlementUseCase checkEntitlementUseCase;

  /**
   * Constructs the check controller.
   *
   * @param checkEntitlementUseCase check orchestration use case
   */
  public CheckController(CheckEntitlementUseCase checkEntitlementUseCase) {
    this.checkEntitlementUseCase = checkEntitlementUseCase;
  }

  /**
   * Evaluates an entitlement check and records a synchronous CHECK audit event.
   *
   * @param request check input
   * @param httpRequest authenticated HTTP request
   * @return completed allowed or denied decision
   */
  @PostMapping("/check")
  @Operation(
      operationId = "checkEnt",
      summary = "Evaluates a transaction against an entitlement and static daily usage")
  public ResponseEntity<CheckEntitlementResponse> checkEnt(
      @RequestBody CheckEntitlementRequest request, HttpServletRequest httpRequest) {
    Session session = requireSession(httpRequest);
    String correlationId = (String) httpRequest.getAttribute(CORRELATION_ID_KEY);
    if (correlationId == null || correlationId.isBlank()) {
      correlationId = java.util.UUID.randomUUID().toString();
    }

    CheckEntitlementResponse response =
        checkEntitlementUseCase.execute(
            request,
            session.heldClients(),
            correlationId,
            session.displayName(),
            session.username());
    return ResponseEntity.ok(response);
  }

  private Session requireSession(HttpServletRequest request) {
    Session session = (Session) request.getAttribute(AUTH_SESSION_ATTR);
    if (session == null) {
      throw new UnauthorizedException("Authentication required");
    }
    return session;
  }
}
