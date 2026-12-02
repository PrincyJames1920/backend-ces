package com.bank.ces.entitlements.api.controller;

import com.bank.ces.entitlements.application.dto.EntitlementResponse;
import com.bank.ces.entitlements.application.dto.EntitlementSearchQuery;
import com.bank.ces.entitlements.application.dto.PagedEntitlementResponse;
import com.bank.ces.entitlements.application.service.GetEntitlementByIdUseCase;
import com.bank.ces.entitlements.application.service.GetEntitlementsUseCase;
import com.bank.ces.entitlements.domain.exception.UnauthorizedException;
import com.bank.ces.entitlements.domain.model.Session;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** REST controller for listing, searching, filtering, sorting, and retrieving entitlements. */
@RestController
@RequestMapping("/api/v1/entitlements")
@Tag(name = "Entitlements", description = "Client-scoped entitlement directory and lookup")
public class EntitlementController {

  private static final String AUTH_SESSION_ATTR = "authSession";

  private final GetEntitlementsUseCase getEntitlementsUseCase;
  private final GetEntitlementByIdUseCase getEntitlementByIdUseCase;

  public EntitlementController(
      GetEntitlementsUseCase getEntitlementsUseCase,
      GetEntitlementByIdUseCase getEntitlementByIdUseCase) {
    this.getEntitlementsUseCase = getEntitlementsUseCase;
    this.getEntitlementByIdUseCase = getEntitlementByIdUseCase;
  }

  @GetMapping
  @Operation(
      operationId = "getEnt",
      summary = "Lists, searches, filters, sorts, and pages entitlements within held clients")
  public ResponseEntity<PagedEntitlementResponse> getEnt(
      @RequestParam(required = false) String search,
      @RequestParam(required = false) String client,
      @RequestParam(required = false) String channel,
      @RequestParam(required = false) String paymentType,
      @RequestParam(required = false) String sort,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "10") int size,
      HttpServletRequest request) {
    Session session = requireSession(request);
    EntitlementSearchQuery query =
        new EntitlementSearchQuery(search, client, channel, paymentType, sort, page, size);
    return ResponseEntity.ok(getEntitlementsUseCase.execute(query, session.heldClients()));
  }

  @GetMapping("/{id}")
  @Operation(
      operationId = "getEntById",
      summary = "Retrieves a single entitlement by composite slug ({accountNumber}-{paymentType})")
  public ResponseEntity<EntitlementResponse> getEntById(
      @PathVariable String id, HttpServletRequest request) {
    Session session = requireSession(request);
    return ResponseEntity.ok(getEntitlementByIdUseCase.execute(id, session.heldClients()));
  }

  private Session requireSession(HttpServletRequest request) {
    Session session = (Session) request.getAttribute(AUTH_SESSION_ATTR);
    if (session == null) {
      throw new UnauthorizedException("Authentication required");
    }
    return session;
  }
}
