package com.bank.ces.entitlements.api.controller;

import com.bank.ces.entitlements.application.dto.CreateEntitlementRequest;
import com.bank.ces.entitlements.application.dto.EntitlementResponse;
import com.bank.ces.entitlements.application.dto.EntitlementSearchQuery;
import com.bank.ces.entitlements.application.dto.PagedEntitlementResponse;
import com.bank.ces.entitlements.application.dto.UpdateEntitlementRequest;
import com.bank.ces.entitlements.application.service.CreateEntitlementUseCase;
import com.bank.ces.entitlements.application.service.GetEntitlementByIdUseCase;
import com.bank.ces.entitlements.application.service.GetEntitlementsUseCase;
import com.bank.ces.entitlements.application.service.UpdateEntitlementUseCase;
import com.bank.ces.entitlements.domain.exception.UnauthorizedException;
import com.bank.ces.entitlements.domain.model.Session;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** REST controller for entitlement management (create, read, update) and audit logging. */
@RestController
@RequestMapping("/api/v1/entitlements")
@Tag(name = "Entitlements", description = "Client-scoped entitlement directory and management")
public class EntitlementController {

  private static final String AUTH_SESSION_ATTR = "authSession";
  private static final String CORRELATION_ID_HEADER = "X-Correlation-Id";

  private final GetEntitlementsUseCase getEntitlementsUseCase;
  private final GetEntitlementByIdUseCase getEntitlementByIdUseCase;
  private final CreateEntitlementUseCase createEntitlementUseCase;
  private final UpdateEntitlementUseCase updateEntitlementUseCase;

  public EntitlementController(
      GetEntitlementsUseCase getEntitlementsUseCase,
      GetEntitlementByIdUseCase getEntitlementByIdUseCase,
      CreateEntitlementUseCase createEntitlementUseCase,
      UpdateEntitlementUseCase updateEntitlementUseCase) {
    this.getEntitlementsUseCase = getEntitlementsUseCase;
    this.getEntitlementByIdUseCase = getEntitlementByIdUseCase;
    this.createEntitlementUseCase = createEntitlementUseCase;
    this.updateEntitlementUseCase = updateEntitlementUseCase;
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

  @PostMapping
  @Operation(
      operationId = "createEnt",
      summary = "Creates a new entitlement with validation, authorization, and audit logging")
  public ResponseEntity<EntitlementResponse> createEnt(
      @Valid @RequestBody CreateEntitlementRequest request, HttpServletRequest httpRequest) {
    Session session = requireSession(httpRequest);
    String correlationId = extractCorrelationId(httpRequest);

    EntitlementResponse response =
        createEntitlementUseCase.execute(
            request, session.heldClients(), correlationId, session.displayName());

    return ResponseEntity.created(URI.create("/api/v1/entitlements/" + response.id()))
        .body(response);
  }

  @PutMapping("/{id}")
  @Operation(
      operationId = "updateEnt",
      summary = "Updates an existing entitlement with mutable field validation and audit logging")
  public ResponseEntity<EntitlementResponse> updateEnt(
      @PathVariable String id,
      @RequestBody UpdateEntitlementRequest request,
      HttpServletRequest httpRequest) {
    Session session = requireSession(httpRequest);
    String correlationId = extractCorrelationId(httpRequest);

    EntitlementResponse response =
        updateEntitlementUseCase.execute(
            id, request, session.heldClients(), correlationId, session.displayName());

    return ResponseEntity.ok(response);
  }

  @DeleteMapping("/{id}")
  @Operation(
      operationId = "deleteEnt",
      summary = "Entitlements cannot be deleted; zero deletion architecture enforced")
  public ResponseEntity<Void> deleteEnt(@PathVariable String id) {
    return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).build();
  }

  /**
   * Extracts the correlation ID from the request headers.
   *
   * @param request the HTTP servlet request
   * @return correlation ID if present, otherwise a new UUID string
   */
  private String extractCorrelationId(HttpServletRequest request) {
    String correlationId = request.getHeader(CORRELATION_ID_HEADER);
    return correlationId != null && !correlationId.isBlank()
        ? correlationId
        : java.util.UUID.randomUUID().toString();
  }

  private Session requireSession(HttpServletRequest request) {
    Session session = (Session) request.getAttribute(AUTH_SESSION_ATTR);
    if (session == null) {
      throw new UnauthorizedException("Authentication required");
    }
    return session;
  }
}
