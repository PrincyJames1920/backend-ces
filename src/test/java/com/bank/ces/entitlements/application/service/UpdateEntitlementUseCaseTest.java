package com.bank.ces.entitlements.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.bank.ces.entitlements.application.dto.EntitlementResponse;
import com.bank.ces.entitlements.application.dto.UpdateEntitlementRequest;
import com.bank.ces.entitlements.application.validator.EntitlementValidator;
import com.bank.ces.entitlements.domain.exception.ForbiddenClientException;
import com.bank.ces.entitlements.domain.exception.NotFoundException;
import com.bank.ces.entitlements.domain.exception.ValidationException;
import com.bank.ces.entitlements.domain.model.AuditEvent;
import com.bank.ces.entitlements.domain.model.AuditEventType;
import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.domain.model.PaymentType;
import com.bank.ces.entitlements.domain.repository.EntitlementRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UpdateEntitlementUseCaseTest {

  @Mock private EntitlementRepository entitlementRepository;
  @Mock private EntitlementValidator entitlementValidator;
  @Mock private AuditService auditService;

  @InjectMocks private UpdateEntitlementUseCase useCase;

  // ============ AC-050: Successful Update ============

  @Test
  @DisplayName("AC-050: execute updates mutable fields and returns 200 OK")
  void shouldSuccessfullyUpdateEntitlement() {
    Entitlement existing =
        new Entitlement(
            "ACC12345-RTP",
            "Qualia",
            "1234",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.00"),
            "D1234");

    UpdateEntitlementRequest request =
        new UpdateEntitlementRequest(
            "New Channel",
            List.of("RTP-Send", "RTP-Receive"),
            new BigDecimal("10000.00"),
            new BigDecimal("100000.00"),
            "D5678");

    when(entitlementRepository.findById("ACC12345-RTP")).thenReturn(Optional.of(existing));
    when(auditService.recordEditEntitlement(
            anyString(), anyString(), anyString(), anyString(), anyString()))
        .thenReturn(mock(AuditEvent.class));

    EntitlementResponse response =
        useCase.execute("ACC12345-RTP", request, List.of("Qualia"), "corr-123", "John Doe");

    assertNotNull(response);
    assertEquals("ACC12345-RTP", response.id());
    assertEquals("Qualia", response.client());
    assertEquals("1234", response.accountNumber());
    assertEquals("New Channel", response.channel());
    assertEquals(List.of("RTP-Send", "RTP-Receive"), response.productEligibility());
    assertEquals(new BigDecimal("10000.00"), response.perTxnLimit());
    assertEquals(new BigDecimal("100000.00"), response.dailyLimit());
    assertEquals("D5678", response.deploymentId());

    verify(entitlementRepository).save(any(Entitlement.class));
    verify(auditService)
        .recordEditEntitlement("corr-123", "John Doe", "Qualia", "1234", "ACC12345-RTP");
  }

  @Test
  @DisplayName("AC-050: execute preserves unchanged fields")
  void shouldPreserveUnchangedFields() {
    Entitlement existing =
        new Entitlement(
            "ACC4567-RTP",
            "Qualia",
            "4567",
            "Qualia Shield",
            List.of("RTP-Send", "RTP-Receive"),
            PaymentType.RTP,
            new BigDecimal("20000.00"),
            new BigDecimal("750000.00"),
            "D1234");

    UpdateEntitlementRequest request =
        new UpdateEntitlementRequest(null, null, new BigDecimal("15000.00"), null, null);

    when(entitlementRepository.findById("ACC4567-RTP")).thenReturn(Optional.of(existing));
    when(auditService.recordEditEntitlement(
            anyString(), anyString(), anyString(), anyString(), anyString()))
        .thenReturn(mock(AuditEvent.class));

    EntitlementResponse response =
        useCase.execute("ACC4567-RTP", request, List.of("Qualia"), "corr-123", "John Doe");

    assertEquals("Qualia Shield", response.channel());
    assertEquals(List.of("RTP-Send", "RTP-Receive"), response.productEligibility());
    assertEquals(new BigDecimal("15000.00"), response.perTxnLimit());
    assertEquals(new BigDecimal("750000.00"), response.dailyLimit());
    assertEquals("D1234", response.deploymentId());
  }

  // ============ NotFoundException ============

  @Test
  @DisplayName("Not found when entitlement does not exist")
  void shouldThrowNotFoundWhenEntitlementDoesNotExist() {
    when(entitlementRepository.findById("nonexistent-RTP")).thenReturn(Optional.empty());

    NotFoundException ex =
        assertThrows(
            NotFoundException.class,
            () ->
                useCase.execute(
                    "nonexistent-RTP",
                    new UpdateEntitlementRequest(null, null, null, null, null),
                    List.of("Qualia"),
                    "corr-123",
                    "John Doe"));

    assertEquals("NOT_FOUND", ex.getCode());
    verify(entitlementRepository, never()).save(any());
    verify(auditService, never())
        .recordEditEntitlement(anyString(), anyString(), anyString(), anyString(), anyString());
  }

  // ============ Authorization Check ============

  @Test
  @DisplayName("Throws ForbiddenClientException when user unauthorized for entitlement's client")
  void shouldThrowForbiddenClientExceptionWhenUnauthorized() {
    Entitlement existing =
        new Entitlement(
            "ACC8901-RTP",
            "SoftPro",
            "8901",
            "SoftPro",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("2500.00"),
            new BigDecimal("250000.00"),
            null);

    when(entitlementRepository.findById("ACC8901-RTP")).thenReturn(Optional.of(existing));

    ForbiddenClientException ex =
        assertThrows(
            ForbiddenClientException.class,
            () ->
                useCase.execute(
                    "ACC8901-RTP",
                    new UpdateEntitlementRequest(null, null, null, null, null),
                    List.of("Qualia"),
                    "corr-123",
                    "John Doe"));

    assertEquals("FORBIDDEN_CLIENT", ex.getCode());
    verify(entitlementRepository, never()).save(any());
  }

  // ============ AC-049: Natural Key Immutability ============

  @Test
  @DisplayName("AC-049: Natural key fields remain unchanged (immutable after creation)")
  void shouldPreserveNaturalKeyFields() {
    Entitlement existing =
        new Entitlement(
            "ACC12345-RTP",
            "Qualia",
            "1234",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.00"),
            "D1234");

    UpdateEntitlementRequest request =
        new UpdateEntitlementRequest("New Channel", List.of("RTP-Receive"), null, null, null);

    when(entitlementRepository.findById("ACC12345-RTP")).thenReturn(Optional.of(existing));
    when(auditService.recordEditEntitlement(
            anyString(), anyString(), anyString(), anyString(), anyString()))
        .thenReturn(mock(AuditEvent.class));

    EntitlementResponse response =
        useCase.execute("ACC12345-RTP", request, List.of("Qualia"), "corr-123", "John Doe");

    assertEquals("Qualia", response.client());
    assertEquals("1234", response.accountNumber());
    assertEquals(PaymentType.RTP, response.paymentType());
  }

  // ============ AC-044: Validation on Update ============

  @Test
  @DisplayName("AC-044: execute throws ValidationException on invalid update request")
  void shouldThrowValidationExceptionOnInvalidUpdate() {
    Entitlement existing =
        new Entitlement(
            "ACC12345-RTP",
            "Qualia",
            "1234",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.00"),
            "D1234");

    UpdateEntitlementRequest request =
        new UpdateEntitlementRequest(null, null, new BigDecimal("0.00"), null, null);

    when(entitlementRepository.findById("ACC12345-RTP")).thenReturn(Optional.of(existing));
    doThrow(new ValidationException("perTxnLimit must be positive"))
        .when(entitlementValidator)
        .validateUpdateRequest(request, existing);

    ValidationException ex =
        assertThrows(
            ValidationException.class,
            () -> useCase.execute("ACC12345-RTP", request, List.of("Qualia"), "corr-123", "John Doe"));

    assertEquals("VALIDATION_ERROR", ex.getCode());
    verify(entitlementRepository, never()).save(any());
    verify(auditService, never())
        .recordEditEntitlement(anyString(), anyString(), anyString(), anyString(), anyString());
  }

  // ============ AC-051: Synchronous Audit Logging ============

  @Test
  @DisplayName("AC-051: execute records EDIT audit event after successful save")
  void shouldRecordAuditEventAfterUpdate() {
    Entitlement existing =
        new Entitlement(
            "5555-RTP",
            "Qualia",
            "5555",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.00"),
            "D1234");

    UpdateEntitlementRequest request =
        new UpdateEntitlementRequest("New Channel", null, new BigDecimal("7000.00"), null, null);

    AuditEvent auditEvent =
        new AuditEvent(
            "event-456",
            "corr-789",
            Instant.now(),
            "Jane Smith",
            AuditEventType.EDIT,
            null,
            "Saved",
            "Qualia",
            "5555",
            java.util.Map.of("entitlementId", "5555-RTP"));

    when(entitlementRepository.findById("5555-RTP")).thenReturn(Optional.of(existing));
    when(auditService.recordEditEntitlement("corr-789", "Jane Smith", "Qualia", "5555", "5555-RTP"))
        .thenReturn(auditEvent);

    EntitlementResponse response =
        useCase.execute("5555-RTP", request, List.of("Qualia"), "corr-789", "Jane Smith");

    assertNotNull(response);
    verify(auditService)
        .recordEditEntitlement("corr-789", "Jane Smith", "Qualia", "5555", "5555-RTP");
  }

  @Test
  @DisplayName("Partial update with only dailyLimit")
  void shouldUpdateOnlyDailyLimitWhenProvided() {
    Entitlement existing =
        new Entitlement(
            "ACC12345-RTP",
            "Qualia",
            "1234",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.00"),
            "D1234");

    UpdateEntitlementRequest request =
        new UpdateEntitlementRequest(null, null, null, new BigDecimal("100000.00"), null);

    when(entitlementRepository.findById("ACC12345-RTP")).thenReturn(Optional.of(existing));
    when(auditService.recordEditEntitlement(
            anyString(), anyString(), anyString(), anyString(), anyString()))
        .thenReturn(mock(AuditEvent.class));

    EntitlementResponse response =
        useCase.execute("ACC12345-RTP", request, List.of("Qualia"), "corr-123", "John Doe");

    assertEquals("Qualia Shield", response.channel());
    assertEquals(List.of("RTP-Send"), response.productEligibility());
    assertEquals(new BigDecimal("5000.00"), response.perTxnLimit());
    assertEquals(new BigDecimal("100000.00"), response.dailyLimit());
    assertEquals("D1234", response.deploymentId());
  }
}
