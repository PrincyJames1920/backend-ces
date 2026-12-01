package com.bank.ces.entitlements.persistence.memory;

import com.bank.ces.entitlements.domain.model.Session;
import com.bank.ces.entitlements.domain.repository.SessionRepository;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

/** Thread-safe in-memory implementation of {@link SessionRepository}. */
@Repository
public class InMemorySessionRepository implements SessionRepository {

  private final Map<String, Session> sessions = new ConcurrentHashMap<>();

  @Override
  public Session save(Session session) {
    sessions.put(session.token(), session);
    return session;
  }

  @Override
  public Optional<Session> findByToken(String token) {
    if (token == null || token.isBlank()) {
      return Optional.empty();
    }
    return Optional.ofNullable(sessions.get(token));
  }

  @Override
  public void deleteByToken(String token) {
    if (token != null) {
      sessions.remove(token);
    }
  }
}
