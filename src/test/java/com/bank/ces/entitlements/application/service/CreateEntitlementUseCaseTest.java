package com.bank.ces.entitlements.application.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.bank.ces.entitlements.application.dto.CreateEntitlementRequest;
import com.bank.ces.entitlements.application.dto.EntitlementResponse;
import com.bank.ces.entitlements.application.validator.EntitlementValidator;
import com.bank.ces.entitlements.domain.exception.DuplicateEntitlementException;
import com.bank.ces.entitlements.domain.exception.ForbiddenClientException;
import com.bank.ces.entitlements.domain.exception.ValidationException;
import com.bank.ces.entitlements.domain.model.AuditEvent;
import com.bank.ces.entitlements.domain.model.AuditEventType;
import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.domain.model.PaymentType;
import com.bank.ces.entitlements.domain.model.Usage;
import com.bank.ces.entitlements.domain.repository.EntitlementRepository;
import com.bank.ces.entitlements.domain.repository.UsageRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CreateEntitlementUseCaseTest {

  @Mock private EntitlementRepository entitlementRepository;
  @Mock private EntitlementValidator entitlementValidator;
  @Mock private AuditService auditService;
  @Mock private UsageRepository usageRepository;

  @InjectMocks private CreateEntitlementUseCase useCase;

  // ============ Usage Initialization for New Entitlements ============

  @Test
  @DisplayName("Creating an entitlement initializes a zero usage record for a new account")
  void shouldInitializeZeroUsageForNewAccount() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "Qualia",
            "3333",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.00"),
            null);

    when(entitlementRepository.findById("3333-RTP")).thenReturn(Optional.empty());
    when(usageRepository.findByAccountNumber("3333")).thenReturn(Optional.empty());
    when(auditService.recordCreateEntitlement(
            anyString(), anyString(), anyString(), anyString(), anyString()))
        .thenReturn(mock(AuditEvent.class));

    useCase.execute(request, List.of("Qualia"), "corr-789", "John Doe");

    ArgumentCaptor<Usage> usageCaptor = ArgumentCaptor.forClass(Usage.class);
    verify(usageRepository).save(usageCaptor.capture());
    assertEquals("3333", usageCaptor.getValue().accountNumber());
    assertEquals(0, BigDecimal.ZERO.compareTo(usageCaptor.getValue().usedToday()));
    assertEquals(2, usageCaptor.getValue().usedToday().scale());
  }

  @Test
  @DisplayName("Usage is saved before the entitlement so checks never see an orphaned entitlement")
  void shouldSaveUsageBeforeEntitlement() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "Qualia",
            "3333",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.00"),
            null);

    when(entitlementRepository.findById("3333-RTP")).thenReturn(Optional.empty());
    when(usageRepository.findByAccountNumber("3333")).thenReturn(Optional.empty());
    when(auditService.recordCreateEntitlement(
            anyString(), anyString(), anyString(), anyString(), anyString()))
        .thenReturn(mock(AuditEvent.class));

    useCase.execute(request, List.of("Qualia"), "corr-789", "John Doe");

    InOrder order = inOrder(usageRepository, entitlementRepository);
    order.verify(usageRepository).save(any(Usage.class));
    order.verify(entitlementRepository).save(any(Entitlement.class));
  }

  @Test
  @DisplayName("Existing usage record for the account is never overwritten on create")
  void shouldNotOverwriteExistingUsageOnCreate() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "Qualia",
            "1234",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.00"),
            "D1234");

    when(entitlementRepository.findById("1234-RTP")).thenReturn(Optional.empty());
    when(usageRepository.findByAccountNumber("1234"))
        .thenReturn(Optional.of(new Usage("1234", new BigDecimal("240000.00"))));
    when(auditService.recordCreateEntitlement(
            anyString(), anyString(), anyString(), anyString(), anyString()))
        .thenReturn(mock(AuditEvent.class));

    useCase.execute(request, List.of("Qualia"), "corr-123", "John Doe");

    verify(usageRepository, never()).save(any(Usage.class));
    verify(entitlementRepository).save(any(Entitlement.class));
  }

  @Test
  @DisplayName("Usage is not initialized when the create request fails validation")
  void shouldNotInitializeUsageWhenValidationFails() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            null,
            "3333",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.00"),
            null);

    doThrow(new ValidationException("client is mandatory"))
        .when(entitlementValidator)
        .validateCreateRequest(request);

    assertThrows(
        ValidationException.class,
        () -> useCase.execute(request, List.of("Qualia"), "corr-123", "John Doe"));

    verify(usageRepository, never()).save(any(Usage.class));
  }

  // ============ AC-048: Successful Creation ============

  @Test
  @DisplayName("AC-048: execute creates entitlement and returns 201 Created")
  void shouldSuccessfullyCreateEntitlement() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "Qualia",
            "1234",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.00"),
            "D1234");

    when(entitlementRepository.findById("1234-RTP")).thenReturn(Optional.empty());
    when(auditService.recordCreateEntitlement(
            anyString(), anyString(), anyString(), anyString(), anyString()))
        .thenReturn(mock(AuditEvent.class));

    EntitlementResponse response =
        useCase.execute(request, List.of("Qualia"), "corr-123", "John Doe");

    assertNotNull(response);
    assertEquals("1234-RTP", response.id());
    assertEquals("Qualia", response.client());
    assertEquals("1234", response.accountNumber());
    assertEquals("Qualia Shield", response.channel());
    assertEquals(PaymentType.RTP, response.paymentType());
    assertEquals(new BigDecimal("5000.00"), response.perTxnLimit());
    assertEquals(new BigDecimal("50000.00"), response.dailyLimit());
    assertEquals("D1234", response.deploymentId());

    verify(entitlementRepository).save(any(Entitlement.class));
    verify(auditService)
        .recordCreateEntitlement("corr-123", "John Doe", "Qualia", "1234", "1234-RTP");
  }

  // ============ AC-042: Mandatory Field Validation ============

  @Test
  @DisplayName("AC-042: execute throws ValidationException when validation fails")
  void shouldThrowValidationExceptionOnInvalidRequest() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            null,
            "1234",
            "Channel",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.00"),
            "D1234");

    doThrow(new ValidationException("client is mandatory"))
        .when(entitlementValidator)
        .validateCreateRequest(request);

    ValidationException ex =
        assertThrows(
            ValidationException.class,
            () -> useCase.execute(request, List.of("Qualia"), "corr-123", "John Doe"));

    assertEquals("VALIDATION_ERROR", ex.getCode());
    assertTrue(ex.getMessage().contains("client is mandatory"));
    verify(entitlementRepository, never()).save(any());
    verify(auditService, never())
        .recordCreateEntitlement(anyString(), anyString(), anyString(), anyString(), anyString());
  }

  // ============ AC-047: Client Authorization ============

  @Test
  @DisplayName("AC-047: execute throws ForbiddenClientException when user unauthorized for client")
  void shouldThrowForbiddenClientExceptionWhenUnauthorized() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "SoftPro",
            "1234",
            "SoftPro",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.00"),
            null);

    ForbiddenClientException ex =
        assertThrows(
            ForbiddenClientException.class,
            () -> useCase.execute(request, List.of("Qualia"), "corr-123", "John Doe"));

    assertEquals("FORBIDDEN_CLIENT", ex.getCode());
    assertTrue(ex.getMessage().contains("SoftPro"));
    verify(entitlementRepository, never()).save(any());
    verify(auditService, never())
        .recordCreateEntitlement(anyString(), anyString(), anyString(), anyString(), anyString());
  }

  @Test
  @DisplayName(
      "AC-047: execute succeeds when user authorized for multiple clients including requested")
  void shouldSucceedWhenAuthorizedForOneOfMultipleClients() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "SoftPro",
            "8901",
            "SoftPro",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("2500.00"),
            new BigDecimal("250000.00"),
            null);

    when(entitlementRepository.findById("8901-RTP")).thenReturn(Optional.empty());
    when(auditService.recordCreateEntitlement(
            anyString(), anyString(), anyString(), anyString(), anyString()))
        .thenReturn(mock(AuditEvent.class));

    EntitlementResponse response =
        useCase.execute(request, List.of("Qualia", "SoftPro"), "corr-123", "John Doe");

    assertNotNull(response);
    assertEquals("8901-RTP", response.id());
    assertEquals("SoftPro", response.client());
    verify(entitlementRepository).save(any(Entitlement.class));
  }

  // ============ AC-046: Duplicate Natural Key Detection ============

  @Test
  @DisplayName("AC-046: execute throws DuplicateEntitlementException when natural key exists")
  void shouldThrowDuplicateEntitlementExceptionWhenKeyExists() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "Qualia",
            "1234",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.00"),
            "D1234");

    Entitlement existing =
        new Entitlement(
            "1234-RTP",
            "Qualia",
            "1234",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.00"),
            "D1234");

    when(entitlementRepository.findById("1234-RTP")).thenReturn(Optional.of(existing));

    DuplicateEntitlementException ex =
        assertThrows(
            DuplicateEntitlementException.class,
            () -> useCase.execute(request, List.of("Qualia"), "corr-123", "John Doe"));

    assertEquals("DUPLICATE_ENTITLEMENT", ex.getCode());
    assertTrue(ex.getMessage().contains("1234"));
    verify(entitlementRepository, never()).save(any());
    verify(auditService, never())
        .recordCreateEntitlement(anyString(), anyString(), anyString(), anyString(), anyString());
  }

  // ============ AC-051: Synchronous Audit Logging ============

  @Test
  @DisplayName("AC-051: execute records CREATE audit event after successful save")
  void shouldRecordAuditEventAfterCreate() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "Qualia",
            "5555",
            "Qualia Shield",
            List.of("RTP-Receive"),
            PaymentType.RTP,
            new BigDecimal("10000.00"),
            new BigDecimal("100000.00"),
            "D5555");

    AuditEvent auditEvent =
        new AuditEvent(
            "event-123",
            "corr-456",
            Instant.now(),
            "Jane Smith",
            AuditEventType.CREATE,
            null,
            "Saved",
            "Qualia",
            "5555",
            java.util.Map.of("entitlementId", "5555-RTP"));

    when(entitlementRepository.findById("5555-RTP")).thenReturn(Optional.empty());
    when(auditService.recordCreateEntitlement(
            "corr-456", "Jane Smith", "Qualia", "5555", "5555-RTP"))
        .thenReturn(auditEvent);

    EntitlementResponse response =
        useCase.execute(request, List.of("Qualia"), "corr-456", "Jane Smith");

    assertNotNull(response);
    ArgumentCaptor<AuditEvent> auditCaptor = ArgumentCaptor.forClass(AuditEvent.class);
    verify(auditService)
        .recordCreateEntitlement("corr-456", "Jane Smith", "Qualia", "5555", "5555-RTP");
  }

  @Test
  @DisplayName("Composite ID built from accountNumber and paymentType")
  void shouldBuildCompositeIdCorrectly() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "Qualia",
            "9999",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.00"),
            "D1234");

    when(entitlementRepository.findById("9999-RTP")).thenReturn(Optional.empty());
    when(auditService.recordCreateEntitlement(
            anyString(), anyString(), anyString(), anyString(), anyString()))
        .thenReturn(mock(AuditEvent.class));

    EntitlementResponse response =
        useCase.execute(request, List.of("Qualia"), "corr-123", "John Doe");

    assertEquals("9999-RTP", response.id());
    ArgumentCaptor<Entitlement> captor = ArgumentCaptor.forClass(Entitlement.class);
    verify(entitlementRepository).save(captor.capture());
    assertEquals("9999-RTP", captor.getValue().id());
  }
}
