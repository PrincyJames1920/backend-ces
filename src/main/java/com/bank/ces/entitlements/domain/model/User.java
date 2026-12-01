package com.bank.ces.entitlements.domain.model;

import java.util.List;

/**
 * Domain representation of an authenticated or seed user.
 *
 * @param username unique user identifier
 * @param passwordHash BCrypt password hash (null for SSO-only users)
 * @param displayName human-readable display name
 * @param role user role (e.g. "Bank User", "Admin")
 * @param authMethod authentication method ("SSO" or "PASSWORD")
 * @param heldClients list of client names the user is authorized to access
 */
public record User(
    String username,
    String passwordHash,
    String displayName,
    String role,
    String authMethod,
    List<String> heldClients) {

  /** Creates an immutable User with a defensive copy of heldClients. */
  public User {
    heldClients = heldClients == null ? List.of() : List.copyOf(heldClients);
  }
}
