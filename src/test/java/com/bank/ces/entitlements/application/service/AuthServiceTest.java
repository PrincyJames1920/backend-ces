package com.bank.ces.entitlements.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.bank.ces.entitlements.application.dto.AuthResult;
import com.bank.ces.entitlements.application.dto.LoginConfigResponse;
import com.bank.ces.entitlements.application.dto.UserProfile;
import com.bank.ces.entitlements.application.port.PasswordVerifier;
import com.bank.ces.entitlements.domain.exception.AdminFallbackDisabledException;
import com.bank.ces.entitlements.domain.exception.UnauthorizedException;
import com.bank.ces.entitlements.domain.model.AuditEvent;
import com.bank.ces.entitlements.domain.model.AuditEventType;
import com.bank.ces.entitlements.domain.model.User;
import com.bank.ces.entitlements.persistence.memory.InMemoryAuditRepository;
import com.bank.ces.entitlements.persistence.memory.InMemorySessionRepository;
import com.bank.ces.entitlements.persistence.memory.InMemoryUserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class AuthServiceTest {

  private static final Instant FIXED_NOW = Instant.parse("2026-12-01T10:00:00Z");
  private static final Clock FIXED_CLOCK = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);

  private InMemoryUserRepository userRepository;
  private InMemorySessionRepository sessionRepository;
  private InMemoryAuditRepository auditRepository;
  private AuditService auditService;
  private PasswordVerifier passwordVerifier;

  @BeforeEach
  void setUp() {
    userRepository = new InMemoryUserRepository();
    sessionRepository = new InMemorySessionRepository();
    auditRepository = new InMemoryAuditRepository();
    auditService = new AuditService(auditRepository, FIXED_CLOCK);
    passwordVerifier = (raw, hash) -> "hash-for-secret".equals(hash) && "secret".equals(raw);

    userRepository.save(
        new User(
            "user@bank.com", null, "Bank User", "Bank User", "SSO", List.of("Qualia", "SoftPro")));
    userRepository.save(
        new User(
            "admin@bank.com",
            "hash-for-secret",
            "Admin",
            "Admin",
            "PASSWORD",
            List.of("Qualia", "SoftPro")));
  }

  @Test
  @DisplayName("US-001 AC-001: SSO sign-in creates session and records SIGN_IN SSO Success audit")
  void shouldSignInViaSsoAndRecordAuditWhenDefaultUserExists() {
    AuthService authService = createAuthService(true);

    AuthResult result = authService.signInSso("corr-sso-1");

    assertThat(UUID.fromString(result.token())).isNotNull();
    assertThat(result.user().displayName()).isEqualTo("Bank User");
    assertThat(result.user().role()).isEqualTo("Bank User");
    assertThat(result.user().heldClients()).containsExactly("Qualia", "SoftPro");
    assertThat(auditRepository.findAll()).hasSize(1);
    AuditEvent event = auditRepository.findAll().get(0);
    assertThat(event.eventType()).isEqualTo(AuditEventType.SIGN_IN);
    assertThat(event.method()).isEqualTo("SSO");
    assertThat(event.result()).isEqualTo("Success");
    assertThat(event.correlationId()).isEqualTo("corr-sso-1");
  }

  @Test
  @DisplayName("US-001 AC-002: Admin login succeeds with valid credentials")
  void shouldSignInAdminAndRecordAuditWhenCredentialsAreValid() {
    AuthService authService = createAuthService(true);

    AuthResult result = authService.signInAdmin("admin@bank.com", "secret", "corr-admin-1");

    assertThat(UUID.fromString(result.token())).isNotNull();
    assertThat(result.user().displayName()).isEqualTo("Admin");
    assertThat(result.user().role()).isEqualTo("Admin");
    assertThat(auditRepository.findAll()).hasSize(1);
    AuditEvent event = auditRepository.findAll().get(0);
    assertThat(event.eventType()).isEqualTo(AuditEventType.SIGN_IN);
    assertThat(event.method()).isEqualTo("ADMIN");
    assertThat(event.result()).isEqualTo("Success");
  }

  @Test
  @DisplayName("US-001 AC-003: Admin login fails with 401 and records Failed audit event")
  void shouldRejectBadCredentialsAndRecordFailedAuditWhenPasswordWrong() {
    AuthService authService = createAuthService(true);

    assertThatThrownBy(() -> authService.signInAdmin("admin@bank.com", "wrong", "corr-fail-1"))
        .isInstanceOf(UnauthorizedException.class)
        .hasMessage("Invalid username or password");

    assertThat(auditRepository.findAll()).hasSize(1);
    AuditEvent event = auditRepository.findAll().get(0);
    assertThat(event.eventType()).isEqualTo(AuditEventType.SIGN_IN);
    assertThat(event.method()).isEqualTo("ADMIN");
    assertThat(event.actor()).isEqualTo("admin@bank.com");
    assertThat(event.result()).isEqualTo("Failed");
  }

  @Test
  @DisplayName("US-001 AC-004: Admin login throws AdminFallbackDisabledException when disabled")
  void shouldRejectAdminLoginWhenFallbackDisabled() {
    AuthService authService = createAuthService(false);

    LoginConfigResponse config = authService.getLoginConfig();
    assertThat(config.adminFallbackEnabled()).isFalse();

    assertThatThrownBy(() -> authService.signInAdmin("admin@bank.com", "secret", "corr-dis-1"))
        .isInstanceOf(AdminFallbackDisabledException.class);
  }

  @Test
  @DisplayName("US-001 AC-005 AC-006 AC-007: getCurrentUser and signOut manage session lifecycle")
  void shouldResolveCurrentUserAndInvalidateSessionWhenSignedOut() {
    AuthService authService = createAuthService(true);
    AuthResult result = authService.signInSso("corr-1");

    UserProfile profile = authService.getCurrentUser(result.token());
    assertThat(profile.displayName()).isEqualTo("Bank User");

    authService.signOut(result.token(), "corr-2");
    assertThat(auditRepository.findAll()).hasSize(2);
    assertThat(auditRepository.findAll().get(1).eventType()).isEqualTo(AuditEventType.SIGN_OUT);
    assertThat(auditRepository.findAll().get(1).result()).isEqualTo("Success");

    assertThatThrownBy(() -> authService.getCurrentUser(result.token()))
        .isInstanceOf(UnauthorizedException.class);
  }

  private AuthService createAuthService(boolean adminFallbackEnabled) {
    return new AuthService(
        userRepository,
        sessionRepository,
        passwordVerifier,
        auditService,
        FIXED_CLOCK,
        adminFallbackEnabled);
  }
}
