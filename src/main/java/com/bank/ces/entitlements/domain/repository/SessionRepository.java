package com.bank.ces.entitlements.domain.repository;

import com.bank.ces.entitlements.domain.model.Session;
import java.util.Optional;

/** Repository contract for active bearer sessions. */
public interface SessionRepository {

  /**
   * Stores a newly created session.
   *
   * @param session session to store
   * @return stored session
   */
  Session save(Session session);

  /**
   * Looks up an active session by its opaque bearer token.
   *
   * @param token bearer token
   * @return matching session if active
   */
  Optional<Session> findByToken(String token);

  /**
   * Invalidates and removes a session by its token.
   *
   * @param token bearer token
   */
  void deleteByToken(String token);
}
