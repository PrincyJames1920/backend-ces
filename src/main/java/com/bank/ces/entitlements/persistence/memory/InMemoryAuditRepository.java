package com.bank.ces.entitlements.persistence.memory;

import com.bank.ces.entitlements.domain.model.AuditEvent;
import com.bank.ces.entitlements.domain.repository.AuditRepository;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.stereotype.Repository;

/** Append-only thread-safe in-memory implementation of {@link AuditRepository}. */
@Repository
public class InMemoryAuditRepository implements AuditRepository {

  private final List<AuditEvent> events = new CopyOnWriteArrayList<>();

  @Override
  public AuditEvent save(AuditEvent event) {
    events.add(event);
    return event;
  }

  @Override
  public Optional<AuditEvent> findById(String id) {
    if (id == null) {
      return Optional.empty();
    }
    return events.stream().filter(event -> id.equals(event.id())).findFirst();
  }

  @Override
  public List<AuditEvent> findAll() {
    return List.copyOf(events);
  }
}
