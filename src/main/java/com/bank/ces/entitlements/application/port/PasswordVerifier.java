package com.bank.ces.entitlements.application.port;

/** Port for verifying raw passwords against encoded password hashes. */
public interface PasswordVerifier {

  /**
   * Verifies whether a raw password matches an encoded hash.
   *
   * @param rawPassword submitted plaintext password
   * @param encodedHash stored password hash
   * @return true if the password matches the hash
   */
  boolean matches(String rawPassword, String encodedHash);
}
