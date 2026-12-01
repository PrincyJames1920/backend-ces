package com.bank.ces.entitlements.persistence.memory;

import com.bank.ces.entitlements.domain.model.User;
import com.bank.ces.entitlements.domain.repository.UserRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Repository;

/** Thread-safe in-memory implementation of {@link UserRepository}. */
@Repository
public class InMemoryUserRepository implements UserRepository {

  private final Map<String, User> users = new ConcurrentHashMap<>();

  @Override
  public void save(User user) {
    users.put(user.username(), user);
  }

  @Override
  public Optional<User> findByUsername(String username) {
    if (username == null) {
      return Optional.empty();
    }
    return Optional.ofNullable(users.get(username));
  }

  @Override
  public Optional<User> findSsoDefaultUser() {
    return users.values().stream()
        .filter(user -> "SSO".equalsIgnoreCase(user.authMethod()))
        .findFirst();
  }

  @Override
  public List<User> findAll() {
    return List.copyOf(users.values());
  }
}
