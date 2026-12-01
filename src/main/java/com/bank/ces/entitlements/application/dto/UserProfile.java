package com.bank.ces.entitlements.application.dto;

import java.util.List;

/**
 * Authenticated user profile returned to callers.
 *
 * @param displayName user's display name (e.g. "Bank User", "Admin")
 * @param role user's role
 * @param heldClients list of client organizations accessible to the user
 */
public record UserProfile(String displayName, String role, List<String> heldClients) {

  /** Creates an immutable UserProfile with a defensive copy of heldClients. */
  public UserProfile {
    heldClients = heldClients == null ? List.of() : List.copyOf(heldClients);
  }
}
