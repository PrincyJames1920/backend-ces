package com.bank.ces.entitlements.persistence.memory;

import com.bank.ces.entitlements.domain.model.Client;
import com.bank.ces.entitlements.domain.repository.ClientRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

/** Thread-safe in-memory implementation of {@link ClientRepository}. */
@Repository
public class InMemoryClientRepository implements ClientRepository {

  private final Map<String, Client> clients = new ConcurrentHashMap<>();

  @Override
  public void save(Client client) {
    clients.put(client.clientId(), client);
  }

  @Override
  public Optional<Client> findById(String clientId) {
    if (clientId == null) {
      return Optional.empty();
    }
    return Optional.ofNullable(clients.get(clientId));
  }

  @Override
  public List<Client> findAll() {
    return List.copyOf(clients.values());
  }
}
