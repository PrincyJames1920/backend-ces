package com.bank.ces.entitlements.infrastructure.security;

import com.bank.ces.entitlements.application.port.PasswordVerifier;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** BCrypt implementation of {@link PasswordVerifier}. */
@Component
public class BcryptPasswordVerifier implements PasswordVerifier {

  private final PasswordEncoder passwordEncoder;

  public BcryptPasswordVerifier(PasswordEncoder passwordEncoder) {
    this.passwordEncoder = passwordEncoder;
  }

  @Override
  public boolean matches(String rawPassword, String encodedHash) {
    if (rawPassword == null || encodedHash == null) {
      return false;
    }
    return passwordEncoder.matches(rawPassword, encodedHash);
  }
}
