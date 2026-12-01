package com.bank.ces.entitlements.domain.repository;

import com.bank.ces.entitlements.domain.model.Client;
import java.util.List;
import java.util.Optional;

/** Repository contract for client organizations. */
public interface ClientRepository {

  /**
   * Saves a client organization.
   *
   * @param client client to store
   */
  void save(Client client);

  /**
   * Finds a client by identifier.
   *
   * @param clientId client identifier
   * @return matching client if present
   */
  Optional<Client> findById(String clientId);

  /**
   * Returns all stored clients.
   *
   * @return list of clients
   */
  List<Client> findAll();
}
