package com.bank.ces.entitlements.domain.service;

import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.domain.model.EntitlementDecision;
import com.bank.ces.entitlements.domain.model.PaymentType;
import com.bank.ces.entitlements.domain.model.Usage;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Pure, I/O-free entitlement decision evaluator. */
public class EntitlementDecisionEngine {

  /**
   * Evaluates a check request against an entitlement and static daily usage.
   *
   * @param accountNumber account identifier
   * @param channel originating channel
   * @param paymentType requested payment rail
   * @param amount requested transaction amount
   * @param entitlement matching entitlement, or null
   * @param usage static usage, or null
   * @return immutable decision
   */
  public EntitlementDecision evaluate(
      String accountNumber,
      String channel,
      PaymentType paymentType,
      BigDecimal amount,
      Entitlement entitlement,
      Usage usage) {
    if (accountNumber == null
        || accountNumber.isBlank()
        || channel == null
        || channel.isBlank()
        || paymentType == null
        || amount == null
        || amount.signum() <= 0
        || amount.scale() > 2) {
      return systemError();
    }

    if (entitlement == null) {
      return denied(
          "NO_ENTITLEMENT",
          "No entitlement found for account "
              + accountNumber
              + " and payment type "
              + formatPaymentType(paymentType));
    }

    if (!accountNumber.trim().equals(entitlement.accountNumber())
        || paymentType != entitlement.paymentType()) {
      return systemError();
    }

    if (entitlement.channel() == null || entitlement.channel().isBlank()) {
      return systemError();
    }
    if (!entitlement.channel().equalsIgnoreCase(channel.trim())) {
      return denied("NOT_ELIGIBLE", "Channel " + channel + " not entitled");
    }

    String paymentTypeName = formatPaymentType(paymentType);
    String requestedProduct = "RTP-Send";
    if (entitlement.productEligibility().stream()
        .noneMatch(product -> product.equalsIgnoreCase(requestedProduct))) {
      return denied(
          "NOT_ELIGIBLE", "Product " + paymentTypeName + " not eligible for this account");
    }

    if (!isValidLimit(entitlement.perTxnLimit())) {
      return systemError();
    }

    BigDecimal perTxnLimit = entitlement.perTxnLimit().setScale(2, RoundingMode.UNNECESSARY);
    BigDecimal evaluatedAmount = amount.setScale(2, RoundingMode.UNNECESSARY);
    if (evaluatedAmount.compareTo(perTxnLimit) > 0) {
      return denied(
          "EXCEEDS_PER_TXN_LIMIT",
          "Amount "
              + formatMoney(amount)
              + " exceeds per-transaction limit of "
              + formatMoney(perTxnLimit));
    }

    if (!isValidLimit(entitlement.dailyLimit())
        || usage == null
        || !isValidUsage(usage.usedToday())) {
      return systemError();
    }
    BigDecimal usedToday = usage.usedToday().setScale(2, RoundingMode.UNNECESSARY);
    BigDecimal dailyLimit = entitlement.dailyLimit().setScale(2, RoundingMode.UNNECESSARY);
    if (usedToday.add(evaluatedAmount).compareTo(dailyLimit) > 0) {
      return denied(
          "EXCEEDS_DAILY_LIMIT",
          "Amount "
              + formatMoney(amount)
              + " would exceed daily limit of "
              + formatMoney(dailyLimit)
              + " (current daily usage: "
              + formatMoney(usedToday)
              + ")");
    }

    return new EntitlementDecision(true, "ALLOWED", "Transaction entitled");
  }

  private EntitlementDecision denied(String reasonCode, String message) {
    return new EntitlementDecision(false, reasonCode, message);
  }

  private EntitlementDecision systemError() {
    return denied("SYSTEM_ERROR", "System error / missing entitlement data");
  }

  private boolean isValidLimit(BigDecimal value) {
    return value != null && value.signum() >= 0 && value.scale() <= 2;
  }

  private boolean isValidUsage(BigDecimal value) {
    return value != null && value.signum() >= 0 && value.scale() <= 2;
  }

  private String formatPaymentType(PaymentType paymentType) {
    return paymentType.name();
  }

  private String formatMoney(BigDecimal amount) {
    return amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString();
  }
}
