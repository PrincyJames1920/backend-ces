package com.bank.ces.entitlements.application.service;

import com.bank.ces.entitlements.application.dto.AuthResult;
import com.bank.ces.entitlements.application.dto.LoginConfigResponse;
import com.bank.ces.entitlements.application.dto.UserProfile;
import com.bank.ces.entitlements.application.port.PasswordVerifier;
import com.bank.ces.entitlements.domain.exception.AdminFallbackDisabledException;
import com.bank.ces.entitlements.domain.exception.UnauthorizedException;
import com.bank.ces.entitlements.domain.model.Session;
import com.bank.ces.entitlements.domain.model.User;
import com.bank.ces.entitlements.domain.repository.SessionRepository;
import com.bank.ces.entitlements.domain.repository.UserRepository;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

/** Application service for mock SSO, administrator fallback sign-in, and session lifecycle. */
public class AuthService {

  private final UserRepository userRepository;
  private final SessionRepository sessionRepository;
  private final PasswordVerifier passwordVerifier;
  private final AuditService auditService;
  private final Clock clock;
  private final boolean adminFallbackEnabled;

  /**
   * Constructs an AuthService.
   *
   * @param userRepository user repository
   * @param sessionRepository session repository
   * @param passwordVerifier password verification port
   * @param auditService audit event service
   * @param clock injected clock
   * @param adminFallbackEnabled whether admin fallback login is enabled
   */
  public AuthService(
      UserRepository userRepository,
      SessionRepository sessionRepository,
      PasswordVerifier passwordVerifier,
      AuditService auditService,
      Clock clock,
      boolean adminFallbackEnabled) {
    this.userRepository = userRepository;
    this.sessionRepository = sessionRepository;
    this.passwordVerifier = passwordVerifier;
    this.auditService = auditService;
    this.clock = clock;
    this.adminFallbackEnabled = adminFallbackEnabled;
  }

  /**
   * Authenticates the caller as the seeded corporate SSO Bank User.
   *
   * @param correlationId request correlation UUID
   * @return authentication result with Bearer token and Bank User profile
   */
  public AuthResult signInSso(String correlationId) {
    User user =
        userRepository
            .findSsoDefaultUser()
            .orElseThrow(() -> new IllegalStateException("Default SSO user is not configured"));
    Session session = createSession(user);
    auditService.recordSignInSuccess(correlationId, user.displayName(), "SSO");
    return new AuthResult(session.token(), toProfile(user));
  }

  /**
   * Authenticates an administrator using username and password when fallback is enabled.
   *
   * @param username submitted username
   * @param password submitted plaintext password
   * @param correlationId request correlation UUID
   * @return authentication result with Bearer token and Admin profile
   */
  public AuthResult signInAdmin(String username, String password, String correlationId) {
    if (!adminFallbackEnabled) {
      throw new AdminFallbackDisabledException();
    }
    Optional<User> candidate = userRepository.findByUsername(username);
    boolean valid =
        candidate.isPresent()
            && "PASSWORD".equalsIgnoreCase(candidate.get().authMethod())
            && candidate.get().passwordHash() != null
            && password != null
            && passwordVerifier.matches(password, candidate.get().passwordHash());

    if (!valid) {
      auditService.recordSignInFailure(correlationId, username, "ADMIN");
      throw new UnauthorizedException("Invalid username or password");
    }

    User admin = candidate.get();
    Session session = createSession(admin);
    auditService.recordSignInSuccess(correlationId, admin.displayName(), "ADMIN");
    return new AuthResult(session.token(), toProfile(admin));
  }

  /**
   * Resolves the current user's profile from an active Bearer token.
   *
   * @param token opaque Bearer token
   * @return active user's profile
   */
  public UserProfile getCurrentUser(String token) {
    Session session =
        sessionRepository
            .findByToken(token)
            .orElseThrow(() -> new UnauthorizedException("Invalid or missing session token"));
    return new UserProfile(session.displayName(), session.role(), session.heldClients());
  }

  /**
   * Invalidates an active session and records a sign-out audit event.
   *
   * @param token opaque Bearer token
   * @param correlationId request correlation UUID
   */
  public void signOut(String token, String correlationId) {
    Session session =
        sessionRepository
            .findByToken(token)
            .orElseThrow(() -> new UnauthorizedException("Invalid or missing session token"));
    sessionRepository.deleteByToken(token);
    auditService.recordSignOut(correlationId, session.displayName());
  }

  /**
   * Returns public authentication configuration.
   *
   * @return login configuration response
   */
  public LoginConfigResponse getLoginConfig() {
    return new LoginConfigResponse(adminFallbackEnabled);
  }

  private Session createSession(User user) {
    Session session =
        new Session(
            UUID.randomUUID().toString(),
            user.username(),
            user.displayName(),
            user.role(),
            user.heldClients(),
            clock.instant());
    return sessionRepository.save(session);
  }

  private static UserProfile toProfile(User user) {
    return new UserProfile(user.displayName(), user.role(), user.heldClients());
  }
}
