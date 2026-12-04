package com.bank.ces.entitlements.infrastructure.config;

import com.bank.ces.entitlements.application.port.PasswordVerifier;
import com.bank.ces.entitlements.application.service.AuditService;
import com.bank.ces.entitlements.application.service.AuthService;
import com.bank.ces.entitlements.application.service.CheckEntitlementUseCase;
import com.bank.ces.entitlements.application.service.CreateEntitlementUseCase;
import com.bank.ces.entitlements.application.service.GetEntitlementByIdUseCase;
import com.bank.ces.entitlements.application.service.GetEntitlementsUseCase;
import com.bank.ces.entitlements.application.service.GetReferenceDataUseCase;
import com.bank.ces.entitlements.application.service.GetReportsUseCase;
import com.bank.ces.entitlements.application.service.UpdateEntitlementUseCase;
import com.bank.ces.entitlements.application.validator.EntitlementValidator;
import com.bank.ces.entitlements.domain.repository.AuditRepository;
import com.bank.ces.entitlements.domain.repository.ClientRepository;
import com.bank.ces.entitlements.domain.repository.DeploymentRepository;
import com.bank.ces.entitlements.domain.repository.EntitlementRepository;
import com.bank.ces.entitlements.domain.repository.SessionRepository;
import com.bank.ces.entitlements.domain.repository.UsageRepository;
import com.bank.ces.entitlements.domain.repository.UserRepository;
import com.bank.ces.entitlements.domain.service.EntitlementDecisionEngine;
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

  @Bean
  public GetEntitlementsUseCase getEntitlementsUseCase(
      EntitlementRepository entitlementRepository) {
    return new GetEntitlementsUseCase(entitlementRepository);
  }

  @Bean
  public GetEntitlementByIdUseCase getEntitlementByIdUseCase(
      EntitlementRepository entitlementRepository) {
    return new GetEntitlementByIdUseCase(entitlementRepository);
  }

  @Bean
  public GetReferenceDataUseCase getReferenceDataUseCase(
      ClientRepository clientRepository, DeploymentRepository deploymentRepository) {
    return new GetReferenceDataUseCase(clientRepository, deploymentRepository);
  }

  @Bean
  public EntitlementValidator entitlementValidator() {
    return new EntitlementValidator();
  }

  @Bean
  public EntitlementDecisionEngine entitlementDecisionEngine() {
    return new EntitlementDecisionEngine();
  }

  @Bean
  public CheckEntitlementUseCase checkEntitlementUseCase(
      EntitlementRepository entitlementRepository,
      UsageRepository usageRepository,
      EntitlementDecisionEngine entitlementDecisionEngine,
      AuditService auditService) {
    return new CheckEntitlementUseCase(
        entitlementRepository, usageRepository, entitlementDecisionEngine, auditService);
  }

  @Bean
  public CreateEntitlementUseCase createEntitlementUseCase(
      EntitlementRepository entitlementRepository,
      EntitlementValidator entitlementValidator,
      AuditService auditService,
      UsageRepository usageRepository) {
    return new CreateEntitlementUseCase(
        entitlementRepository, entitlementValidator, auditService, usageRepository);
  }

  @Bean
  public UpdateEntitlementUseCase updateEntitlementUseCase(
      EntitlementRepository entitlementRepository,
      EntitlementValidator entitlementValidator,
      AuditService auditService) {
    return new UpdateEntitlementUseCase(entitlementRepository, entitlementValidator, auditService);
  }

  @Bean
  public GetReportsUseCase getReportsUseCase(
      AuditRepository auditRepository, EntitlementRepository entitlementRepository, Clock clock) {
    return new GetReportsUseCase(auditRepository, entitlementRepository, clock);
  }
}
