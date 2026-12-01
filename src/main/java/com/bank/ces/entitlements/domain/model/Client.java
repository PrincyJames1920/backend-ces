package com.bank.ces.entitlements.domain.model;

import java.util.List;

/**
 * Client organization and its affiliated originating channels.
 *
 * @param clientId unique client identifier
 * @param clientName client display name
 * @param channels originating channel names owned by the client
 */
public record Client(String clientId, String clientName, List<String> channels) {

  /** Creates an immutable Client with a defensive copy of channels. */
  public Client {
    channels = channels == null ? List.of() : List.copyOf(channels);
  }
}
