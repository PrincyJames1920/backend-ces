package com.bank.ces.entitlements.application.dto;

import com.bank.ces.entitlements.domain.model.Client;
import java.util.List;

/**
 * Reference client organization response DTO with nested originating channels.
 *
 * @param clientId unique client identifier
 * @param clientName client display name
 * @param channels originating channel names owned by the client
 */
public record ClientResponse(String clientId, String clientName, List<String> channels) {

  /** Creates an immutable ClientResponse with a defensive copy of channels. */
  public ClientResponse {
    channels = channels == null ? List.of() : List.copyOf(channels);
  }

  /**
   * Maps a domain {@link Client} to a {@link ClientResponse}.
   *
   * @param client domain client
   * @return mapped response DTO
   */
  public static ClientResponse from(Client client) {
    return new ClientResponse(client.clientId(), client.clientName(), client.channels());
  }
}
