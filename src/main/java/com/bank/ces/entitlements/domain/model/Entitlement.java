package com.bank.ces.entitlements.domain.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Payment entitlement configuration for an account and payment type.
 *
 * @param id composite slug identifier ({accountNumber}-{paymentType})
 * @param client owning client name
 * @param accountNumber digit string preserving leading zeros
 * @param channel originating channel name
 * @param productEligibility eligible products (e.g. "RTP-Send")
 * @param paymentType payment rail
 * @param perTxnLimit maximum single-transaction amount
 * @param dailyLimit maximum daily aggregate amount
 * @param deploymentId optional deployment target identifier
 */
public record Entitlement(
    String id,
    String client,
    String accountNumber,
    String channel,
    List<String> productEligibility,
    PaymentType paymentType,
    BigDecimal perTxnLimit,
    BigDecimal dailyLimit,
    String deploymentId) {

  /** Creates an immutable Entitlement with a defensive copy of productEligibility. */
  public Entitlement {
    productEligibility = productEligibility == null ? List.of() : List.copyOf(productEligibility);
  }
}
