package com.bank.ces.entitlements.domain.repository;

import com.bank.ces.entitlements.domain.model.User;
import java.util.List;
import java.util.Optional;

/** Repository contract for user accounts. */
public interface UserRepository {

  /**
   * Saves or replaces a user by username.
   *
   * @param user user to store
   */
  void save(User user);

  /**
   * Finds a user by username.
   *
   * @param username user identifier
   * @return matching user if present
   */
  Optional<User> findByUsername(String username);

  /**
   * Finds the default SSO user account.
   *
   * @return default SSO user if present
   */
  Optional<User> findSsoDefaultUser();

  /**
   * Returns all stored users.
   *
   * @return list of users
   */
  List<User> findAll();
}
