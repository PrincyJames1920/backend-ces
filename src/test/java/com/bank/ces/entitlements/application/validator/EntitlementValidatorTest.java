package com.bank.ces.entitlements.application.validator;

import static org.junit.jupiter.api.Assertions.*;

import com.bank.ces.entitlements.application.dto.CreateEntitlementRequest;
import com.bank.ces.entitlements.application.dto.UpdateEntitlementRequest;
import com.bank.ces.entitlements.domain.exception.ValidationException;
import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.domain.model.PaymentType;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EntitlementValidatorTest {

  private final EntitlementValidator validator = new EntitlementValidator();

  // ============ AC-042: Mandatory Field Validation ============

  @Test
  @DisplayName("AC-042: validateCreateRequest throws ValidationException when client is null")
  void shouldRejectNullClient() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            null,
            "1234",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.00"),
            "D1234");

    ValidationException ex =
        assertThrows(ValidationException.class, () -> validator.validateCreateRequest(request));
    assertTrue(ex.getMessage().contains("client is mandatory"));
  }

  @Test
  @DisplayName(
      "AC-042: validateCreateRequest throws ValidationException when accountNumber is blank")
  void shouldRejectBlankAccountNumber() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "Qualia",
            "   ",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.00"),
            "D1234");

    ValidationException ex =
        assertThrows(ValidationException.class, () -> validator.validateCreateRequest(request));
    assertTrue(ex.getMessage().contains("accountNumber is mandatory"));
  }

  @Test
  @DisplayName("AC-042: validateCreateRequest throws ValidationException when channel is null")
  void shouldRejectNullChannel() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "Qualia",
            "1234",
            null,
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.00"),
            "D1234");

    ValidationException ex =
        assertThrows(ValidationException.class, () -> validator.validateCreateRequest(request));
    assertTrue(ex.getMessage().contains("channel is mandatory"));
  }

  @Test
  @DisplayName(
      "AC-042: validateCreateRequest throws ValidationException when productEligibility is empty")
  void shouldRejectEmptyProductEligibility() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "Qualia",
            "1234",
            "Qualia Shield",
            List.of(),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.00"),
            "D1234");

    ValidationException ex =
        assertThrows(ValidationException.class, () -> validator.validateCreateRequest(request));
    assertTrue(ex.getMessage().contains("productEligibility is mandatory"));
  }

  @Test
  @DisplayName("AC-042: validateCreateRequest throws ValidationException when paymentType is null")
  void shouldRejectNullPaymentType() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "Qualia",
            "1234",
            "Qualia Shield",
            List.of("RTP-Send"),
            null,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.00"),
            "D1234");

    ValidationException ex =
        assertThrows(ValidationException.class, () -> validator.validateCreateRequest(request));
    assertTrue(ex.getMessage().contains("paymentType is mandatory"));
  }

  @Test
  @DisplayName("AC-042: validateCreateRequest throws ValidationException when perTxnLimit is null")
  void shouldRejectNullPerTxnLimit() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "Qualia",
            "1234",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            null,
            new BigDecimal("50000.00"),
            "D1234");

    ValidationException ex =
        assertThrows(ValidationException.class, () -> validator.validateCreateRequest(request));
    assertTrue(ex.getMessage().contains("perTxnLimit is mandatory"));
  }

  @Test
  @DisplayName("AC-042: validateCreateRequest throws ValidationException when dailyLimit is null")
  void shouldRejectNullDailyLimit() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "Qualia",
            "1234",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            null,
            "D1234");

    ValidationException ex =
        assertThrows(ValidationException.class, () -> validator.validateCreateRequest(request));
    assertTrue(ex.getMessage().contains("dailyLimit is mandatory"));
  }

  // ============ AC-043: Decimal Scale Validation ============

  @Test
  @DisplayName(
      "AC-043: validateCreateRequest throws ValidationException when perTxnLimit exceeds scale 2")
  void shouldRejectPerTxnLimitWithExcessiveScale() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "Qualia",
            "1234",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.123"),
            new BigDecimal("50000.00"),
            "D1234");

    ValidationException ex =
        assertThrows(ValidationException.class, () -> validator.validateCreateRequest(request));
    assertTrue(ex.getMessage().contains("perTxnLimit exceeds maximum decimal scale"));
  }

  @Test
  @DisplayName(
      "AC-043: validateCreateRequest throws ValidationException when dailyLimit exceeds scale 2")
  void shouldRejectDailyLimitWithExcessiveScale() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "Qualia",
            "1234",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("50000.9999"),
            "D1234");

    ValidationException ex =
        assertThrows(ValidationException.class, () -> validator.validateCreateRequest(request));
    assertTrue(ex.getMessage().contains("dailyLimit exceeds maximum decimal scale"));
  }

  // ============ AC-044: Positivity & Relational Checks ============

  @Test
  @DisplayName("AC-044: validateCreateRequest throws ValidationException when perTxnLimit <= 0")
  void shouldRejectNonPositivePerTxnLimit() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "Qualia",
            "1234",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("0.00"),
            new BigDecimal("50000.00"),
            "D1234");

    ValidationException ex =
        assertThrows(ValidationException.class, () -> validator.validateCreateRequest(request));
    assertTrue(ex.getMessage().contains("perTxnLimit must be positive"));
  }

  @Test
  @DisplayName("AC-044: validateCreateRequest throws ValidationException when dailyLimit <= 0")
  void shouldRejectNonPositiveDailyLimit() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "Qualia",
            "1234",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("-1.00"),
            "D1234");

    ValidationException ex =
        assertThrows(ValidationException.class, () -> validator.validateCreateRequest(request));
    assertTrue(ex.getMessage().contains("dailyLimit must be positive"));
  }

  @Test
  @DisplayName(
      "AC-044: validateCreateRequest throws ValidationException when dailyLimit < perTxnLimit")
  void shouldRejectDailyLimitLessThanPerTxnLimit() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "Qualia",
            "1234",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("4999.00"),
            "D1234");

    ValidationException ex =
        assertThrows(ValidationException.class, () -> validator.validateCreateRequest(request));
    assertTrue(ex.getMessage().contains("dailyLimit must be greater than or equal to perTxnLimit"));
  }

  // ============ AC-045: Global Per-Transaction Limit Cap ============

  @Test
  @DisplayName(
      "AC-045: validateCreateRequest throws ValidationException when perTxnLimit > 25000.00")
  void shouldRejectPerTxnLimitExceedingGlobalCap() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "Qualia",
            "1234",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("25000.01"),
            new BigDecimal("100000.00"),
            "D1234");

    ValidationException ex =
        assertThrows(ValidationException.class, () -> validator.validateCreateRequest(request));
    assertTrue(
        ex.getMessage().contains("perTxnLimit exceeds global maximum ceiling of $25,000.00"));
  }

  @Test
  @DisplayName("AC-045: validateCreateRequest accepts perTxnLimit exactly at global cap")
  void shouldAcceptPerTxnLimitAtGlobalCap() {
    CreateEntitlementRequest request =
        new CreateEntitlementRequest(
            "Qualia",
            "1234",
            "Qualia Shield",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("25000.00"),
            new BigDecimal("100000.00"),
            "D1234");

    assertDoesNotThrow(() -> validator.validateCreateRequest(request));
  }

  // ============ AC-049: Natural Key Immutability on Update ============

  @Test
  @DisplayName(
      "AC-049: validateUpdateRequest accepts update request (immutable fields not checked in DTO)")
  void shouldAcceptUpdateRequest() {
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

    assertDoesNotThrow(() -> validator.validateUpdateRequest(request, existing));
  }

  @Test
  @DisplayName(
      "AC-044 & AC-049: validateUpdateRequest validates updated limits when perTxnLimit provided")
  void shouldValidatePerTxnLimitInUpdate() {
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

    ValidationException ex =
        assertThrows(
            ValidationException.class, () -> validator.validateUpdateRequest(request, existing));
    assertTrue(ex.getMessage().contains("perTxnLimit must be positive"));
  }

  @Test
  @DisplayName(
      "AC-044 & AC-049: validateUpdateRequest validates daily limit relationship on update")
  void shouldValidateLimitRelationshipInUpdate() {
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
            null, null, new BigDecimal("10000.00"), new BigDecimal("5000.00"), null);

    ValidationException ex =
        assertThrows(
            ValidationException.class, () -> validator.validateUpdateRequest(request, existing));
    assertTrue(ex.getMessage().contains("dailyLimit must be greater than or equal to perTxnLimit"));
  }

  @Test
  @DisplayName(
      "AC-043: validateUpdateRequest throws exception when update perTxnLimit exceeds scale 2")
  void shouldRejectUpdateWithExcessiveScalePerTxnLimit() {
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
        new UpdateEntitlementRequest(null, null, new BigDecimal("10000.123"), null, null);

    ValidationException ex =
        assertThrows(
            ValidationException.class, () -> validator.validateUpdateRequest(request, existing));
    assertTrue(ex.getMessage().contains("perTxnLimit exceeds maximum decimal scale"));
  }

  @Test
  @DisplayName("Valid create request passes all validations")
  void shouldAcceptValidCreateRequest() {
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

    assertDoesNotThrow(() -> validator.validateCreateRequest(request));
  }

  @Test
  @DisplayName("Valid create request with null deploymentId passes all validations")
  void shouldAcceptValidCreateRequestWithoutDeploymentId() {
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

    assertDoesNotThrow(() -> validator.validateCreateRequest(request));
  }
}
