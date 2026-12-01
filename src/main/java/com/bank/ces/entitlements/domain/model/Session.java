package com.bank.ces.entitlements.domain.model;

import java.time.Instant;
import java.util.List;

/**
 * Active authenticated session bound to an opaque Bearer token.
 *
 * @param token opaque UUID Bearer token
 * @param username authenticated user's username
 * @param displayName user's display name
 * @param role user's role
 * @param heldClients client organizations accessible in this session
 * @param createdAt UTC timestamp when the session was established
 */
public record Session(
    String token,
    String username,
    String displayName,
    String role,
    List<String> heldClients,
    Instant createdAt) {

  /** Creates an immutable Session with a defensive copy of heldClients. */
  public Session {
    heldClients = heldClients == null ? List.of() : List.copyOf(heldClients);
  }
}
