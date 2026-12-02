package com.bank.ces.entitlements.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.bank.ces.entitlements.application.dto.CheckEntitlementRequest;
import com.bank.ces.entitlements.application.dto.CheckEntitlementResponse;
import com.bank.ces.entitlements.domain.model.AuditEvent;
import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.domain.model.PaymentType;
import com.bank.ces.entitlements.domain.model.Usage;
import com.bank.ces.entitlements.domain.repository.AuditRepository;
import com.bank.ces.entitlements.domain.repository.EntitlementRepository;
import com.bank.ces.entitlements.domain.repository.UsageRepository;
import com.bank.ces.entitlements.domain.service.EntitlementDecisionEngine;
import com.bank.ces.entitlements.persistence.memory.InMemoryAuditRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CheckEntitlementUseCaseTest {

  @Test
  @DisplayName("US-007 AC-071/073: missing usage record fails closed and is audited")
  void shouldFailClosedWhenUsageRecordIsMissing() {
    EntitlementRepository entitlementRepository = mock(EntitlementRepository.class);
    UsageRepository usageRepository = mock(UsageRepository.class);
    AuditService auditService = mock(AuditService.class);
    Entitlement entitlement =
        new Entitlement(
            "1234-RTP",
            "Qualia",
            "1234",
            "Web",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("20000.00"),
            "D1234");
    when(entitlementRepository.findById("1234-RTP")).thenReturn(Optional.of(entitlement));
    when(usageRepository.findByAccountNumber("1234")).thenReturn(Optional.empty());
    CheckEntitlementUseCase useCase =
        new CheckEntitlementUseCase(
            entitlementRepository, usageRepository, new EntitlementDecisionEngine(), auditService);

    CheckEntitlementResponse response =
        useCase.execute(
            new CheckEntitlementRequest("1234", "Web", PaymentType.RTP, new BigDecimal("100.00")),
            List.of("Qualia"),
            "c49a0d4f-2a31-4c79-b60b-28f9d11ff852",
            "Bank User",
            "user@bank.com");

    assertThat(response.allowed()).isFalse();
    assertThat(response.reason()).isEqualTo("SYSTEM_ERROR");
    verify(auditService)
        .recordCheck(
            "c49a0d4f-2a31-4c79-b60b-28f9d11ff852",
            "Bank User",
            "user@bank.com",
            "Qualia",
            "1234",
            "Web",
            "RTP",
            new BigDecimal("100.00"),
            false,
            "SYSTEM_ERROR",
            "System error / missing entitlement data",
            null);
  }

  @Test
  @DisplayName("US-007 AC-071/073: invalid static usage fails closed and is audited")
  void shouldAuditInvalidUsageWithoutRounding() {
    EntitlementRepository entitlementRepository = mock(EntitlementRepository.class);
    UsageRepository usageRepository = mock(UsageRepository.class);
    AuditRepository auditRepository = new InMemoryAuditRepository();
    Entitlement entitlement =
        new Entitlement(
            "1234-RTP",
            "Qualia",
            "1234",
            "Web",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("20000.00"),
            "D1234");
    when(entitlementRepository.findById("1234-RTP")).thenReturn(Optional.of(entitlement));
    when(usageRepository.findByAccountNumber("1234"))
        .thenReturn(Optional.of(new Usage("1234", new BigDecimal("0.001"))));
    CheckEntitlementUseCase useCase =
        new CheckEntitlementUseCase(
            entitlementRepository,
            usageRepository,
            new EntitlementDecisionEngine(),
            new AuditService(auditRepository, Clock.systemUTC()));

    CheckEntitlementResponse response =
        useCase.execute(
            new CheckEntitlementRequest("1234", "Web", PaymentType.RTP, new BigDecimal("100.00")),
            List.of("Qualia"),
            "c49a0d4f-2a31-4c79-b60b-28f9d11ff852",
            "Bank User",
            "user@bank.com");

    assertThat(response.allowed()).isFalse();
    assertThat(response.reason()).isEqualTo("SYSTEM_ERROR");
    assertThat(auditRepository.findAll()).hasSize(1);
    AuditEvent event = auditRepository.findAll().get(0);
    assertThat(event.details())
        .containsEntry("reasonCode", "SYSTEM_ERROR")
        .containsEntry("usedToday", "0.001");
  }

  @Test
  @DisplayName("US-007: usage lookup failures fail closed and are audited")
  void shouldFailClosedWhenUsageLookupFails() {
    EntitlementRepository entitlementRepository = mock(EntitlementRepository.class);
    UsageRepository usageRepository = mock(UsageRepository.class);
    AuditService auditService = mock(AuditService.class);
    Entitlement entitlement =
        new Entitlement(
            "1234-RTP",
            "Qualia",
            "1234",
            "Web",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("20000.00"),
            "D1234");
    when(entitlementRepository.findById("1234-RTP")).thenReturn(Optional.of(entitlement));
    when(usageRepository.findByAccountNumber("1234"))
        .thenThrow(new IllegalStateException("usage store unavailable"));
    CheckEntitlementUseCase useCase =
        new CheckEntitlementUseCase(
            entitlementRepository, usageRepository, new EntitlementDecisionEngine(), auditService);

    CheckEntitlementResponse response =
        useCase.execute(
            new CheckEntitlementRequest("1234", "Web", PaymentType.RTP, new BigDecimal("100.00")),
            List.of("Qualia"),
            "c49a0d4f-2a31-4c79-b60b-28f9d11ff852",
            "Bank User",
            "user@bank.com");

    assertThat(response.allowed()).isFalse();
    assertThat(response.reason()).isEqualTo("SYSTEM_ERROR");
    verify(auditService)
        .recordCheck(
            "c49a0d4f-2a31-4c79-b60b-28f9d11ff852",
            "Bank User",
            "user@bank.com",
            "Qualia",
            "1234",
            "Web",
            "RTP",
            new BigDecimal("100.00"),
            false,
            "SYSTEM_ERROR",
            "System error / missing entitlement data",
            null);
  }

  @Test
  @DisplayName("US-007: entitlement lookup failures fail closed and are audited")
  void shouldFailClosedWhenEntitlementLookupFails() {
    EntitlementRepository entitlementRepository = mock(EntitlementRepository.class);
    UsageRepository usageRepository = mock(UsageRepository.class);
    AuditService auditService = mock(AuditService.class);
    when(entitlementRepository.findById("1234-RTP"))
        .thenThrow(new IllegalStateException("entitlement store unavailable"));
    CheckEntitlementUseCase useCase =
        new CheckEntitlementUseCase(
            entitlementRepository, usageRepository, new EntitlementDecisionEngine(), auditService);

    CheckEntitlementResponse response =
        useCase.execute(
            new CheckEntitlementRequest("1234", "Web", PaymentType.RTP, new BigDecimal("100.00")),
            List.of("Qualia"),
            "c49a0d4f-2a31-4c79-b60b-28f9d11ff852",
            "Bank User",
            "user@bank.com");

    assertThat(response.allowed()).isFalse();
    assertThat(response.reason()).isEqualTo("SYSTEM_ERROR");
    verifyNoInteractions(usageRepository);
    verify(auditService)
        .recordCheck(
            "c49a0d4f-2a31-4c79-b60b-28f9d11ff852",
            "Bank User",
            "user@bank.com",
            null,
            "1234",
            "Web",
            "RTP",
            new BigDecimal("100.00"),
            false,
            "SYSTEM_ERROR",
            "System error / missing entitlement data",
            null);
  }
}
