package com.bank.ces.entitlements.persistence.memory;

import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.domain.repository.EntitlementRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

/** Thread-safe in-memory implementation of {@link EntitlementRepository}. */
@Repository
public class InMemoryEntitlementRepository implements EntitlementRepository {

  private final Map<String, Entitlement> entitlements = new ConcurrentHashMap<>();

  @Override
  public void save(Entitlement entitlement) {
    entitlements.put(entitlement.id(), entitlement);
  }

  @Override
  public Optional<Entitlement> findById(String id) {
    if (id == null) {
      return Optional.empty();
    }
    return Optional.ofNullable(entitlements.get(id));
  }

  @Override
  public List<Entitlement> findAll() {
    return List.copyOf(entitlements.values());
  }
}
