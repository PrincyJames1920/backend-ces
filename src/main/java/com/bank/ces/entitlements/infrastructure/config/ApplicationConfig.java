package com.bank.ces.entitlements.infrastructure.config;

import com.bank.ces.entitlements.application.port.PasswordVerifier;
import com.bank.ces.entitlements.application.service.AuditService;
import com.bank.ces.entitlements.application.service.AuthService;
import com.bank.ces.entitlements.domain.repository.AuditRepository;
import com.bank.ces.entitlements.domain.repository.SessionRepository;
import com.bank.ces.entitlements.domain.repository.UserRepository;
import java.time.Clock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Wires pure application-layer services as Spring beans. */
@Configuration
@EnableConfigurationProperties(AuthProperties.class)
public class ApplicationConfig {

  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  public AuditService auditService(AuditRepository auditRepository, Clock clock) {
    return new AuditService(auditRepository, clock);
  }

  @Bean
  public AuthService authService(
      UserRepository userRepository,
      SessionRepository sessionRepository,
      PasswordVerifier passwordVerifier,
      AuditService auditService,
      Clock clock,
      AuthProperties authProperties) {
    return new AuthService(
        userRepository,
        sessionRepository,
        passwordVerifier,
        auditService,
        clock,
        authProperties.isEnabled());
  }
}
