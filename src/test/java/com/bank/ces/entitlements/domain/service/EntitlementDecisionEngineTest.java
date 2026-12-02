package com.bank.ces.entitlements.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.domain.model.EntitlementDecision;
import com.bank.ces.entitlements.domain.model.PaymentType;
import com.bank.ces.entitlements.domain.model.Usage;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EntitlementDecisionEngineTest {

  private EntitlementDecisionEngine engine;

  @BeforeEach
  void setUp() {
    engine = new EntitlementDecisionEngine();
  }

  @Test
  @DisplayName("US-007 AC-065: returns NO_ENTITLEMENT when no entitlement exists")
  void shouldDenyMissingEntitlement() {
    EntitlementDecision result =
        engine.evaluate("9999", "Web", PaymentType.RTP, new BigDecimal("100.00"), null, null);

    assertThat(result.allowed()).isFalse();
    assertThat(result.reasonCode()).isEqualTo("NO_ENTITLEMENT");
    assertThat(result.message())
        .isEqualTo("No entitlement found for account 9999 and payment type RTP");
  }

  @Test
  @DisplayName("US-007 AC-066: channel gate takes precedence over product eligibility")
  void shouldDenyWrongChannelBeforeProductEligibility() {
    Entitlement entitlement =
        entitlement("1234", "Web", List.of("RTP-Receive"), "5000.00", "20000.00");

    EntitlementDecision result =
        engine.evaluate(
            "1234",
            "API",
            PaymentType.RTP,
            new BigDecimal("100.00"),
            entitlement,
            new Usage("1234", new BigDecimal("0.00")));

    assertThat(result.reasonCode()).isEqualTo("NOT_ELIGIBLE");
    assertThat(result.message()).isEqualTo("Channel API not entitled");
  }

  @Test
  @DisplayName("US-007 AC-067: denies RTP-Send when product eligibility excludes it")
  void shouldDenyExcludedProduct() {
    Entitlement entitlement =
        entitlement("1234", "Web", List.of("RTP-Receive"), "5000.00", "20000.00");

    EntitlementDecision result =
        engine.evaluate(
            "1234",
            "Web",
            PaymentType.RTP,
            new BigDecimal("100.00"),
            entitlement,
            new Usage("1234", new BigDecimal("0.00")));

    assertThat(result.reasonCode()).isEqualTo("NOT_ELIGIBLE");
    assertThat(result.message()).isEqualTo("Product RTP not eligible for this account");
  }

  @Test
  @DisplayName("US-007 AC-067: empty product eligibility list denies the requested product")
  void shouldDenyEmptyEligibilityList() {
    Entitlement entitlement = entitlement("1234", "Web", null, "5000.00", "20000.00");
    EntitlementDecision result =
        engine.evaluate(
            "1234",
            "Web",
            PaymentType.RTP,
            new BigDecimal("100.00"),
            entitlement,
            new Usage("1234", new BigDecimal("0.00")));

    assertThat(result.reasonCode()).isEqualTo("NOT_ELIGIBLE");
  }

  @Test
  @DisplayName("US-007 AC-071: fails closed when entitlement identity does not match request")
  void shouldFailClosedForMismatchedEntitlementIdentity() {
    Usage usage = new Usage("1234", new BigDecimal("0.00"));
    BigDecimal amount = new BigDecimal("100.00");
    Entitlement mismatchedAccount =
        new Entitlement(
            "1234-RTP",
            "Qualia",
            "9999",
            "Web",
            List.of("RTP-Send"),
            PaymentType.RTP,
            new BigDecimal("5000.00"),
            new BigDecimal("20000.00"),
            "D1234");
    Entitlement missingPaymentType =
        new Entitlement(
            "1234-RTP",
            "Qualia",
            "1234",
            "Web",
            List.of("RTP-Send"),
            null,
            new BigDecimal("5000.00"),
            new BigDecimal("20000.00"),
            "D1234");

    assertSystemError("1234", "Web", PaymentType.RTP, amount, mismatchedAccount, usage);
    assertSystemError("1234", "Web", PaymentType.RTP, amount, missingPaymentType, usage);
  }

  @Test
  @DisplayName(
      "US-007 AC-068: equality is allowed and one cent above per-transaction limit is denied")
  void shouldEnforcePerTransactionBoundary() {
    Entitlement entitlement =
        entitlement("1234", "Web", List.of("RTP-Send"), "5000.00", "20000.00");
    Usage usage = new Usage("1234", new BigDecimal("0.00"));

    EntitlementDecision allowed =
        engine.evaluate(
            "1234", "Web", PaymentType.RTP, new BigDecimal("5000.00"), entitlement, usage);
    EntitlementDecision denied =
        engine.evaluate(
            "1234", "Web", PaymentType.RTP, new BigDecimal("5000.01"), entitlement, usage);

    assertThat(allowed.allowed()).isTrue();
    assertThat(denied.reasonCode()).isEqualTo("EXCEEDS_PER_TXN_LIMIT");
    assertThat(denied.message())
        .isEqualTo("Amount 5000.01 exceeds per-transaction limit of 5000.00");
  }

  @Test
  @DisplayName("US-007 AC-069: one cent above remaining daily capacity is denied")
  void shouldEnforceDailyBoundary() {
    Entitlement entitlement =
        entitlement("1234", "Web", List.of("RTP-Send"), "5000.00", "20000.00");
    Usage usage = new Usage("1234", new BigDecimal("18000.00"));

    EntitlementDecision allowed =
        engine.evaluate(
            "1234", "Web", PaymentType.RTP, new BigDecimal("2000.00"), entitlement, usage);
    EntitlementDecision denied =
        engine.evaluate(
            "1234", "Web", PaymentType.RTP, new BigDecimal("2000.01"), entitlement, usage);

    assertThat(allowed.allowed()).isTrue();
    assertThat(denied.reasonCode()).isEqualTo("EXCEEDS_DAILY_LIMIT");
    assertThat(denied.message())
        .isEqualTo(
            "Amount 2000.01 would exceed daily limit of 20000.00"
                + " (current daily usage: 18000.00)");
  }

  @Test
  @DisplayName("US-007 AC-070: returns ALLOWED for a transaction that passes every rule")
  void shouldAllowEligibleTransaction() {
    Entitlement entitlement =
        entitlement("1234", "Web", List.of("RTP-Send"), "5000.00", "20000.00");
    EntitlementDecision result =
        engine.evaluate(
            "1234",
            "Web",
            PaymentType.RTP,
            new BigDecimal("100.00"),
            entitlement,
            new Usage("1234", new BigDecimal("0.00")));

    assertThat(result).isEqualTo(new EntitlementDecision(true, "ALLOWED", "Transaction entitled"));
  }

  @Test
  @DisplayName("US-007 AC-071: fail closes when required data is missing")
  void shouldFailClosedForMissingUsage() {
    Entitlement entitlement =
        entitlement("1234", "Web", List.of("RTP-Send"), "5000.00", "20000.00");

    EntitlementDecision result =
        engine.evaluate(
            "1234", "Web", PaymentType.RTP, new BigDecimal("100.00"), entitlement, null);

    assertThat(result.allowed()).isFalse();
    assertThat(result.reasonCode()).isEqualTo("SYSTEM_ERROR");
    assertThat(result.message()).isEqualTo("System error / missing entitlement data");
  }

  @Test
  @DisplayName("US-007 AC-071: fail closes for invalid evaluator inputs and missing fields")
  void shouldFailClosedForInvalidEvaluatorInputs() {
    Entitlement validEntitlement =
        entitlement("1234", "Web", List.of("RTP-Send"), "5000.00", "20000.00");
    Usage validUsage = new Usage("1234", new BigDecimal("0.00"));
    BigDecimal validAmount = new BigDecimal("100.00");

    assertSystemError(null, "Web", PaymentType.RTP, validAmount, validEntitlement, validUsage);
    assertSystemError(" ", "Web", PaymentType.RTP, validAmount, validEntitlement, validUsage);
    assertSystemError("1234", null, PaymentType.RTP, validAmount, validEntitlement, validUsage);
    assertSystemError("1234", " ", PaymentType.RTP, validAmount, validEntitlement, validUsage);
    assertSystemError("1234", "Web", null, validAmount, validEntitlement, validUsage);
    assertSystemError("1234", "Web", PaymentType.RTP, null, validEntitlement, validUsage);
    assertSystemError(
        "1234", "Web", PaymentType.RTP, BigDecimal.ZERO, validEntitlement, validUsage);
    assertSystemError(
        "1234", "Web", PaymentType.RTP, new BigDecimal("1.001"), validEntitlement, validUsage);
    assertSystemError(
        "1234",
        "Web",
        PaymentType.RTP,
        validAmount,
        entitlement("1234", null, List.of("RTP-Send"), "5000.00", "20000.00"),
        validUsage);
    assertSystemError(
        "1234",
        "Web",
        PaymentType.RTP,
        validAmount,
        entitlement("1234", " ", List.of("RTP-Send"), "5000.00", "20000.00"),
        validUsage);
    assertSystemError(
        "1234",
        "Web",
        PaymentType.RTP,
        validAmount,
        entitlementWithLimits("1234", "Web", List.of("RTP-Send"), null, new BigDecimal("20000.00")),
        validUsage);
    assertSystemError(
        "1234",
        "Web",
        PaymentType.RTP,
        validAmount,
        entitlementWithLimits(
            "1234",
            "Web",
            List.of("RTP-Send"),
            new BigDecimal("-1.00"),
            new BigDecimal("20000.00")),
        validUsage);
    assertSystemError(
        "1234",
        "Web",
        PaymentType.RTP,
        validAmount,
        entitlementWithLimits(
            "1234",
            "Web",
            List.of("RTP-Send"),
            new BigDecimal("5000.001"),
            new BigDecimal("20000.00")),
        validUsage);
    assertSystemError(
        "1234",
        "Web",
        PaymentType.RTP,
        validAmount,
        entitlementWithLimits("1234", "Web", List.of("RTP-Send"), new BigDecimal("5000.00"), null),
        validUsage);
    assertSystemError(
        "1234",
        "Web",
        PaymentType.RTP,
        validAmount,
        entitlementWithLimits(
            "1234", "Web", List.of("RTP-Send"), new BigDecimal("5000.00"), new BigDecimal("-1.00")),
        validUsage);
    assertSystemError(
        "1234",
        "Web",
        PaymentType.RTP,
        validAmount,
        entitlementWithLimits(
            "1234",
            "Web",
            List.of("RTP-Send"),
            new BigDecimal("5000.00"),
            new BigDecimal("20000.001")),
        validUsage);
    assertSystemError(
        "1234", "Web", PaymentType.RTP, validAmount, validEntitlement, new Usage("1234", null));
    assertSystemError(
        "1234",
        "Web",
        PaymentType.RTP,
        validAmount,
        validEntitlement,
        new Usage("1234", new BigDecimal("-1.00")));
    assertSystemError(
        "1234",
        "Web",
        PaymentType.RTP,
        validAmount,
        validEntitlement,
        new Usage("1234", new BigDecimal("0.001")));
  }

  private void assertSystemError(
      String accountNumber,
      String channel,
      PaymentType paymentType,
      BigDecimal amount,
      Entitlement entitlement,
      Usage usage) {
    EntitlementDecision result =
        engine.evaluate(accountNumber, channel, paymentType, amount, entitlement, usage);
    assertThat(result.allowed()).isFalse();
    assertThat(result.reasonCode()).isEqualTo("SYSTEM_ERROR");
  }

  private Entitlement entitlement(
      String account, String channel, List<String> products, String perTxn, String daily) {
    return entitlementWithLimits(
        account,
        channel,
        products,
        perTxn == null ? null : new BigDecimal(perTxn),
        daily == null ? null : new BigDecimal(daily));
  }

  private Entitlement entitlementWithLimits(
      String account, String channel, List<String> products, BigDecimal perTxn, BigDecimal daily) {
    return new Entitlement(
        account + "-RTP",
        "Qualia",
        account,
        channel,
        products,
        PaymentType.RTP,
        perTxn,
        daily,
        "D1234");
  }
}
