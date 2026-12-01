package com.bank.ces.entitlements.api.controller;

import com.bank.ces.entitlements.api.dto.LoginRequest;
import com.bank.ces.entitlements.application.dto.AuthResult;
import com.bank.ces.entitlements.application.dto.LoginConfigResponse;
import com.bank.ces.entitlements.application.dto.UserProfile;
import com.bank.ces.entitlements.application.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** REST controller for mock corporate SSO, administrator fallback sign-in, and session routes. */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Mock SSO, admin fallback login, and session lifecycle")
public class AuthController {

  private static final Logger log = LoggerFactory.getLogger(AuthController.class);
  private static final String AUTH_TOKEN_ATTR = "authToken";
  private static final String CORRELATION_ID_KEY = "correlationId";

  private final AuthService authService;

  public AuthController(AuthService authService) {
    this.authService = authService;
  }

  @PostMapping("/sso")
  @Operation(
      operationId = "signInSso",
      summary = "Simulates corporate SSO login and establishes a Bank User session")
  public ResponseEntity<AuthResult> signInSso() {
    String correlationId = MDC.get(CORRELATION_ID_KEY);
    AuthResult result = authService.signInSso(correlationId);
    log.info("SSO sign-in succeeded for {}", result.user().displayName());
    return ResponseEntity.ok(result);
  }

  @PostMapping("/login")
  @Operation(
      operationId = "signInAdmin",
      summary = "Validates administrator credentials against BCrypt hash")
  public ResponseEntity<AuthResult> signInAdmin(@Valid @RequestBody LoginRequest request) {
    String correlationId = MDC.get(CORRELATION_ID_KEY);
    AuthResult result =
        authService.signInAdmin(request.username(), request.password(), correlationId);
    log.info("Admin sign-in succeeded for {}", result.user().displayName());
    return ResponseEntity.ok(result);
  }

  @PostMapping("/logout")
  @Operation(
      operationId = "signOut",
      summary = "Invalidates the active bearer session and records an audit event")
  public ResponseEntity<Void> signOut(HttpServletRequest request) {
    String token = (String) request.getAttribute(AUTH_TOKEN_ATTR);
    String correlationId = MDC.get(CORRELATION_ID_KEY);
    authService.signOut(token, correlationId);
    log.info("User signed out");
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/me")
  @Operation(
      operationId = "getCurrentUser",
      summary = "Returns the active user profile and held clients")
  public ResponseEntity<UserProfile> getCurrentUser(HttpServletRequest request) {
    String token = (String) request.getAttribute(AUTH_TOKEN_ATTR);
    return ResponseEntity.ok(authService.getCurrentUser(token));
  }

  @GetMapping("/config")
  @Operation(
      operationId = "getLoginConfig",
      summary = "Returns public authentication configuration")
  public ResponseEntity<LoginConfigResponse> getLoginConfig() {
    return ResponseEntity.ok(authService.getLoginConfig());
  }
}
