package com.bank.ces.entitlements.application.dto;

import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.domain.model.PaymentType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Entitlement API response DTO with scale-2 monetary limits.
 *
 * @param id composite slug identifier ({accountNumber}-{paymentType})
 * @param client owning client name
 * @param accountNumber digit string preserving leading zeros
 * @param channel originating channel name
 * @param productEligibility eligible products (e.g. "RTP-Send")
 * @param paymentType payment rail
 * @param perTxnLimit maximum single-transaction limit (scale 2)
 * @param dailyLimit maximum daily aggregate limit (scale 2)
 * @param deploymentId optional deployment target identifier
 */
public record EntitlementResponse(
    String id,
    String client,
    String accountNumber,
    String channel,
    List<String> productEligibility,
    PaymentType paymentType,
    BigDecimal perTxnLimit,
    BigDecimal dailyLimit,
    String deploymentId) {

  /** Creates an immutable EntitlementResponse with a defensive copy of productEligibility. */
  public EntitlementResponse {
    productEligibility = productEligibility == null ? List.of() : List.copyOf(productEligibility);
  }

  /**
   * Maps a domain {@link Entitlement} to an {@link EntitlementResponse}.
   *
   * @param entitlement domain entitlement
   * @return mapped response DTO
   */
  public static EntitlementResponse from(Entitlement entitlement) {
    return new EntitlementResponse(
        entitlement.id(),
        entitlement.client(),
        entitlement.accountNumber(),
        entitlement.channel(),
        entitlement.productEligibility(),
        entitlement.paymentType(),
        entitlement.perTxnLimit().setScale(2, RoundingMode.UNNECESSARY),
        entitlement.dailyLimit().setScale(2, RoundingMode.UNNECESSARY),
        entitlement.deploymentId());
  }
}
